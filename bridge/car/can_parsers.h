#pragma once

#include <chrono>
#include <deque>
#include <map>
#include <memory>
#include <set>
#include <unordered_map>
#include <utility>
#include <vector>
#include <string>
#include <string_view>
#include <cstring>
#include "dbc/dbcfile.h"

class CANParsers {
public:
    // Buses given the same DBC text share one parsed DBCFile: the DashKit's two buses use one DBC, and parsing it
    // is most of the cost of creating a decoder.
    void addBus(int busIndex, const std::string& dbcContent) {
        for (const auto& [content, dbc] : parsed_) {
            if (content == dbcContent) {
                busDbcFiles_[busIndex] = dbc;
                return;
            }
        }
        auto dbc = std::make_shared<DBCFile>("bus_" + std::to_string(busIndex), dbcContent);
        parsed_.emplace_back(dbcContent, dbc);
        busDbcFiles_[busIndex] = dbc;
    }

    // Pre-resolve all (msgName, sigName) pairs per bus to avoid expensive runtime lookups.
    // Must be called once after all addBus() calls.
    void buildCache() {
        parsed_.clear();  // only needed while buses are added
        busSignalCache_.clear();
        for (const auto& [busIdx, dbc] : busDbcFiles_) {
            auto& cache = busSignalCache_[busIdx & 3];
            for (const auto& [addr, msg] : dbc->getMessages()) {
                for (const auto* sig : msg.getSignals()) {
                    std::string key = msg.name + "::" + sig->name;
                    cache[key] = { msg.address, sig };
                }
            }
        }
    }

    void updateFrame(int bus, uint32_t address, const uint8_t* data, size_t len) {
        const auto now = std::chrono::steady_clock::now();
        uint64_t key = frameKey(bus, address);
        auto& stored = latestFrames_[key];
        stored.resize(len);
        std::memcpy(stored.data(), data, len);
        lastSeen_[key] = now;
        // COMMA_status (0x7F0) is not in the DashKit's used-message list. The
        // badge tells a live comma from the timeout zero by how these frames arrive.
        if ((bus & 3) == 1 && address == 0x7F0) {
            bool nonzero = false;
            for (size_t i = 0; i < len; i++) if (data[i]) { nonzero = true; break; }
            auto& q = commaArrivals_;
            q.push_back({now, nonzero});
            auto cutoff = now - std::chrono::seconds(6);
            while (!q.empty() && q.front().at < cutoff) q.pop_front();
        }
    }

    // 0x7F0 arrivals inside `window`. previousWithinGap is set when another
    // frame landed within `gap` before the latest one (the latest may be the
    // only event, in which case it is false).
    struct FrameStream {
        int count = 0;
        int nonzero = 0;
        bool any = false;
        bool lastNonzero = false;
        bool previousWithinGap = false;
    };
    FrameStream frameStream(int bus, uint32_t address, std::chrono::milliseconds window,
                            std::chrono::milliseconds gap) const {
        FrameStream out;
        if ((bus & 3) != 1 || address != 0x7F0 || commaArrivals_.empty()) return out;
        const auto now = std::chrono::steady_clock::now();
        const auto start = now - window;
        const FrameEvent* prev = nullptr;
        const FrameEvent* last = nullptr;
        for (const auto& e : commaArrivals_) {
            if (e.at >= start) {
                out.count++;
                if (e.nonzero) out.nonzero++;
                out.any = true;
            }
            prev = last;
            last = &e;
        }
        if (!last || last->at < start) return {};
        out.lastNonzero = last->nonzero;
        if (prev && last->at - prev->at <= gap) out.previousWithinGap = true;
        return out;
    }

    double get(int bus, std::string_view msgName, std::string_view sigName) const {
        int maskedBus = bus & 3;
        auto busIt = busSignalCache_.find(maskedBus);
        if (busIt == busSignalCache_.end()) return 0.0;

        auto it = busIt->second.find(signalKey(msgName, sigName));
        if (it == busIt->second.end()) return 0.0;

        const auto& cached = it->second;
        if (recording_) used_.insert(frameKey(maskedBus, cached.address));
        auto frameIt = latestFrames_.find(frameKey(maskedBus, cached.address));
        if (frameIt == latestFrames_.end()) return 0.0;

        double value = 0.0;
        cached.signal->getValue(frameIt->second.data(), frameIt->second.size(), &value);
        return value;
    }

    // Unscaled signal bits; false if the signal is unknown, no frame has been
    // seen, or the frame's multiplexor doesn't select this signal.
    bool getRaw(int bus, std::string_view msgName, std::string_view sigName, uint64_t* out,
                size_t minLength = 0) const {
        int maskedBus = bus & 3;
        auto busIt = busSignalCache_.find(maskedBus);
        if (busIt == busSignalCache_.end()) return false;

        auto it = busIt->second.find(signalKey(msgName, sigName));
        if (it == busIt->second.end()) return false;

        const auto& cached = it->second;
        if (recording_) used_.insert(frameKey(maskedBus, cached.address));
        auto frameIt = latestFrames_.find(frameKey(maskedBus, cached.address));
        if (frameIt == latestFrames_.end() || frameIt->second.size() < minLength) return false;

        return cached.signal->getRawBits(frameIt->second.data(), frameIt->second.size(), out);
    }

    // True if the signal's message has had a frame within maxAge. getRaw() keeps returning the last
    // bytes after a message stops, so a mapper that must not trust a stale value checks this first.
    bool fresh(int bus, std::string_view msgName, std::string_view sigName, std::chrono::milliseconds maxAge) const {
        int maskedBus = bus & 3;
        auto busIt = busSignalCache_.find(maskedBus);
        if (busIt == busSignalCache_.end()) return false;
        auto it = busIt->second.find(signalKey(msgName, sigName));
        if (it == busIt->second.end()) return false;
        auto seen = lastSeen_.find(frameKey(maskedBus, it->second.address));
        if (seen == lastSeen_.end()) return false;
        return std::chrono::steady_clock::now() - seen->second <= maxAge;
    }

    // The DBC name of a message on a bus, or "" if none of that bus's DBCs has it.
    std::string messageName(int bus, uint32_t address) const {
        for (const auto& [busIdx, dbc] : busDbcFiles_) {
            if ((busIdx & 3) != (bus & 3)) continue;
            const auto& msgs = dbc->getMessages();
            auto it = msgs.find(address);
            if (it != msgs.end()) return it->second.name;
        }
        return "";
    }

    // Subscription discovery (see car/can_subscriptions.h): between begin and
    // end, every message a get()/getRaw() resolves in the DBC is remembered,
    // whether or not a frame for it has arrived. Returns (bus, address) pairs
    // sorted by bus, then address.
    void beginRecording() const {
        used_.clear();
        recording_ = true;
    }

    std::vector<std::pair<int, uint32_t>> endRecording() const {
        recording_ = false;
        std::vector<std::pair<int, uint32_t>> out;
        out.reserve(used_.size());
        for (uint64_t key : used_) {
            out.emplace_back(static_cast<int>(key >> 32), static_cast<uint32_t>(key));
        }
        used_.clear();
        return out;
    }

private:
    struct CachedSignal {
        uint32_t address;
        const cabana::Signal* signal;
    };

    // "msg::sig" in a reused buffer: the mappers look up dozens of signals per
    // update, and a lookup now allocates nothing.
    static const std::string& signalKey(std::string_view msgName, std::string_view sigName) {
        thread_local std::string key;
        key.assign(msgName);
        key += "::";
        key += sigName;
        return key;
    }

    static inline uint64_t frameKey(int bus, uint32_t address) {
        return (static_cast<uint64_t>(bus & 3) << 32) | address;
    }

    struct FrameEvent {
        std::chrono::steady_clock::time_point at;
        bool nonzero = false;
    };

    std::map<int, std::shared_ptr<DBCFile>> busDbcFiles_;
    std::vector<std::pair<std::string, std::shared_ptr<DBCFile>>> parsed_;  // DBC text -> parsed, until buildCache()
    std::map<uint64_t, std::vector<uint8_t>> latestFrames_;
    std::deque<FrameEvent> commaArrivals_;
    std::unordered_map<uint64_t, std::chrono::steady_clock::time_point> lastSeen_;
    std::map<int, std::unordered_map<std::string, CachedSignal>> busSignalCache_;
    mutable bool recording_ = false;
    mutable std::set<uint64_t> used_;
};

#pragma once

#include "car/can_parsers.h"
#include "car/can_subscriptions.h"
#include "car/car_state.h"
#include "car/car_state_mapper.h"
#include "car/cars/tesla.h"
#include <algorithm>
#include <vector>
#include <memory>
#include <string>

inline std::unique_ptr<CarStateMapper> createMapper(const std::string& vehicleType) {
    if (vehicleType == "dashkit") return std::make_unique<TeslaDashKitMapper>();
    if (vehicleType == "tesla_juniper") return std::make_unique<TeslaJuniperMapper>();
    return nullptr;
}

class VehicleDecoder {
public:
    VehicleDecoder(const std::vector<std::string>& dbcContents,
                   const std::vector<int>& busIndices,
                   const std::string& vehicleType) {
        for (size_t i = 0; i < dbcContents.size(); i++) {
            parsers_.addBus(busIndices[i], dbcContents[i]);
        }
        parsers_.buildCache();
        mapper_ = createMapper(vehicleType);
        vehicleType_ = vehicleType;
    }

    // The CAN filter payload a DashKit needs for this vehicle (see
    // car/can_subscriptions.h); empty if the vehicle type has no mapper.
    std::vector<uint8_t> canFilterPayload() const {
        return encodeCanFilter(subscriptions());
    }

    // The background subset of canFilterPayload(): only the messages isBackgroundMessage() keeps.
    std::vector<uint8_t> backgroundCanFilterPayload() const {
        std::vector<std::pair<int, uint32_t>> keep;
        for (const auto& s : subscriptions()) {
            if (isBackgroundMessage(parsers_.messageName(s.first, s.second))) keep.push_back(s);
        }
        return encodeCanFilter(keep);
    }

    void updateFrame(int bus, uint32_t address, const uint8_t* data, size_t len) {
        parsers_.updateFrame(bus, address, data, len);
    }

    void updateMapper() {
        if (mapper_) mapper_->update(parsers_, state_);
    }

    // One BLE packet's frames: the mapper runs once, in finishPacket(), and
    // before a frame that would overwrite one of the same message it hasn't
    // seen yet, so multiplexed messages (TPMS, VIN, liftgate) still reach it
    // page by page.
    void addPacketFrame(int bus, uint32_t address, const uint8_t* data, size_t len) {
        uint64_t key = (static_cast<uint64_t>(bus & 3) << 32) | address;
        if (std::find(pending_.begin(), pending_.end(), key) != pending_.end()) finishPacket();
        pending_.push_back(key);
        parsers_.updateFrame(bus, address, data, len);
    }

    void finishPacket() {
        if (pending_.empty()) return;
        updateMapper();
        pending_.clear();
    }

    CarState& state() { return state_; }

private:
    // The (bus, id) list the mapper reads, probed once with a throwaway mapper so the live one keeps its state.
    const std::vector<std::pair<int, uint32_t>>& subscriptions() const {
        if (!subscriptionsProbed_) {
            subscriptionsProbed_ = true;
            if (auto probe = createMapper(vehicleType_)) subscriptions_ = probeCanSubscriptions(parsers_, *probe);
        }
        return subscriptions_;
    }
    mutable bool subscriptionsProbed_ = false;
    mutable std::vector<std::pair<int, uint32_t>> subscriptions_;

    CANParsers parsers_;
    std::unique_ptr<CarStateMapper> mapper_;
    std::string vehicleType_;
    CarState state_;
    std::vector<uint64_t> pending_;  // messages of the current packet not mapped yet
};

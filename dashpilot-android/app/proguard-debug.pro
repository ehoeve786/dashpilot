# Debug (daily-driver) builds only: R8 still shrinks and optimizes, but keeps the original class and method names,
# so LeakCanary traces and stack traces read without a mapping file.
-dontobfuscate

# AutoTune Mobile — Alpha 1

Independent offline Android vocal processing project. Reference device: Honor Magic V5 and PreSonus AudioBox GO.
This alpha is a USB monitoring diagnostic, not yet a pitch corrector. Uses native AAudio directly on API 28+, with exclusive/low-latency requests and shared fallback. No external DSP dependency.
Select USB input/output, mic channel, buffer bursts and start with headphone volume low. Disable hardware direct monitoring (turn AudioBox GO mix toward playback) to assess software monitoring alone. Do not connect loudspeakers or make acoustic feedback loops.
Displays actual routes, sample rate, buffer durations, xruns, short reads and peak. Buffer durations are NOT round-trip latency. Measure physical loopback with suitable line-level equipment before claiming <10 ms. Stop if noise or dropouts. No BandLab integration yet.
Build with Gradle 8.9, JDK 17, Android SDK 35, NDK 27.2.12479018 and CMake 3.22.1. CI publishes debug APK artifact when successful. Hardware validation pending.

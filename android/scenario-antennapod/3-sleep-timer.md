A bug of the sleep timer drains the battery. In its last seconds, the timer which counts the time (`ClockSleepTimer`) listens to the accelerometer, so that a shake resets it. When the timer is then reset, or extended with a longer time, it keeps listening to the sensor, during the whole new countdown. It must stop listening as soon as its remaining time is updated, and listen again only in the last seconds.

Fix it, and cover both cases, reset and extension, with unit tests. The tests of the modules you change must pass, and the debug app must build.

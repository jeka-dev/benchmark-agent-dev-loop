Users who let AntennaPod download the episodes of their queue automatically see them downloaded in a random order: when the limit of downloaded episodes is reached and a place becomes free, the newest episode is downloaded, instead of the next one of the queue.

The automatic download must take the new episodes of the inbox first, from the newest to the oldest, as now, then the episodes of the queue, in the order of the queue.

Fix it where the episodes are loaded from the database, and cover it with unit tests of the automatic download. The tests of the modules you change must pass, and the debug app must build.

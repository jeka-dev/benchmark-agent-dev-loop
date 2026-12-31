This directory holds the sources of AntennaPod, an Android podcast player. It is built with {tool}. Read `CLAUDE.md` first: it has the commands of the build. The build ran once on this machine: everything passed.

Users report podcasts whose episodes have no date, or a wrong one. Their feeds use the old time zones of RFC 822, as in `Thu, 17 Dec 2026 00:41:00 UT`. Dates ending with `UT` or `Z` must be read as UTC. The other single letters, the military zones (`A` to `Y`, without `J`), are also read as UTC: RFC 2822 says to treat them as `-0000`.

Fix it, and cover it with unit tests. The tests of the modules you change must pass, and the debug app must build.

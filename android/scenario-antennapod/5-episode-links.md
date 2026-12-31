Add links to an episode: a user shares an episode, and AntennaPod opens it on the phone of someone else.

**The link** is `https://antennapod.org/deeplink/episode?url=<feed URL>`, followed by these parameters, each one only when its value is known: `title` (title of the podcast), `eGuid` (identifier of the episode), `eTitle` (title of the episode), `eDate` (publication date, in milliseconds), `eMedia` (URL of the media file), and `eTime` (position in seconds), only with a media URL, and when the position is shared. The values are encoded. In the URLs and in the identifier, `htt` and the dots are percent-encoded too, so that messaging applications don't see a URL in the URL.

**Sharing**, in `ShareUtils`:
- `static String getEpisodeDeepLink(FeedItem item, boolean withPosition)` returns the link.
- `static String getSocialFeedItemShareText(FeedItem item, boolean withPosition, boolean abbreviate)` replaces the method of the same name: its context parameter goes away. The text is now the title of the podcast and of the episode, as before, an empty line, then the link. It has no more the web page of the episode, its media file, nor its position. When abbreviated, the link is cut at the same length as the URLs were. Remove the strings that are not used anymore.

**Reading**, in `UrlChecker`:
- `static boolean isEpisodeDeeplink(String url)` recognizes these links, and also `antennapod-subscribe://episode?...`, with the same parameters. `antennapod-subscribe://episodes.example.org/feed` isn't one.
- `prepareUrl` returns the URL of the feed for such a link, and `isDeeplinkWithoutUrl` is true when it has no `url` parameter.
- `static String extractDeeplink(String text)` returns the first `antennapod.org/deeplink/...` link of a shared text, or the text itself when it has none.

**Opening**: the application opens these links, as it does for the subscription ones, and also finds them in a text shared with it. It loads the feed, then shows the episode; when it doesn't find it, it shows the feed. A package-private class `EpisodeMatcher`, in the package of `OnlineFeedViewActivity`, finds the episode: `static FeedItem findEpisode(List<FeedItem> items, String guid, String title, Long date)`. An episode with this identifier wins. Else, it is the one with the same title, compared as `FeedItemDuplicateGuesser` does, whose date is the closest, within one day. An unknown date, given or of the episode, counts as no difference, and the first episode wins a tie. It returns null when there is none.

Cover it with unit tests. All the unit tests of the project must pass, and the debug app must build.

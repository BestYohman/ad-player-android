# AD Player for Android - what changed

Each version below is a release on GitHub (Releases, "v1.8.0" and so on). The newest is also "AD Player (latest)".

## 1.73.0 - 2027-01-01
- Android TV: pressing Home stops a video, as Back does, and its place is kept. So does changing the input or turning the
  TV off while it plays. Playing together, only the TV leaves. Audiobooks play on, and a phone can still send something to
  the TV with the app closed.

## 1.72.0 - 2027-01-01
- Letters down the left side of Movies and Shows: press H to go to the ones starting with H (The, A and An are ignored). On a phone you can also slide a finger along them. On a TV, press Left from the first column to get to them. With the no-vision layout there's a Jump to a letter button. They show when the list is sorted by title. Needs the PC at 2.99.0.
- A movie's or episode's page shows which audio track and subtitles it will play with, and each can be changed there - also while it's playing.
- Audio and subtitles is there again while playing together, on a phone and on a TV. Each person keeps their own track; the others wait a moment while it changes.
- Listening to just the sound of a movie or episode: its audio track can be changed too, and the one you chose for a title is used.
- On a TV, Down from the time bar goes to Play / Pause, so Audio and subtitles is always two presses to the right. Its box opens with the remote on the track that's playing.
- Fixed: with the no-vision layout, the search filters were white writing on light grey.

## 1.71.0 - 2026-12-29
- Skip openings by themselves is in Settings, Playback, with a server that is only for listening too. AD Player Server 0.9.0 finds the openings of TV shows itself.

## 1.70.0 - 2026-12-27
- Fixed: a phone or TV left paused could take a book, movie or episode back to its old place after you had gone on with it on another device.
- Play, after it has been paused for a while, looks for a newer place first and carries on from there - in the car too. Needs the PC at 2.98.3.

## 1.69.0 - 2026-12-26
- With a server that has no videos, only sound to listen to (AD Player Server 0.5.2): the lists and buttons about videos, subtitles and what has no audio description are gone - Shows without audio description, Requests, With AD, Video quality, Skip openings. It says finished and Continue listening instead of watched and watching.
- A title that is only sound plays as sound, whatever Play on is set to on this phone.

## 1.68.0 - 2026-12-25
- Admin, Add my own AD: send a described file you have for a movie or a TV episode - a sound file, a zip, or a whole described video. You check what it's for, then it is added like any other AD. Also on a movie's and a season's page in Admin, Library. Needs the PC at 2.98.0.

## 1.67.2 - 2026-12-23
- Fixed: playing together, after Pause and Play the phone started about 0.3 seconds late and took about 10 seconds to catch up. It was started a little early on purpose, then paused again just before everyone started.
- How early it starts is learnt separately for the phone's speaker and for Bluetooth.

## 1.67.1 - 2026-12-23
- Fixed: playing together, the phone started in step and then sped up and ended slightly ahead, every time. Android changes its answer about where the sound is a moment after each start, though the sound doesn't change. The phone now stays as it started, and only evens out real differences.
- This phone's timing with the TV can be changed by 0.05 seconds too.

## 1.67.0 - 2026-12-23
- Control only opens the player, as if it played here: the cover, the time bar, chapters, bookmarks, speed and the same buttons, with Join to listen and Done controlling. You can look around meanwhile; the small player at the bottom stays.
- Fixed: playing together, the phone could go on speeding up after it was already in step, and end up slightly ahead of the others (most often in the first half minute after pressing Play). It now reads where the sound really is several times a second; before, one reading, often 0.2 seconds or more off, was used for 10 seconds.
- Fixed: it no longer speeds up or slows down in the first 2 seconds after a start, before it knows how far off it is.

## 1.66.0 - 2026-12-23
- Control only: when a play together partner (or your own TV) is playing something and you may control it, its card has Control only beside Join. You can play, pause, skip, change chapter or episode, and stop it from here without joining to listen. Who may is in Settings, Who can control playing together.
- With the PC at 2.95.0: what your partner plays counts in your History and Stats too, not only your place.

## 1.65.0 - 2026-12-23
- Play together partners, audiobooks: Save my place first. Before Keep me updated moves your place, where you were is kept as a bookmark. Off unless you turn it on (Partners on the book's page).

## 1.64.1 - 2026-12-23
- Fixed: a book or audio-only listen could lose a moment of sound about a second after it started.
- Fixed: on a TV with a Dolby soundbar, a book could then report a place slightly ahead and unsteady until the next skip, which the others playing together followed.

## 1.64.0 - 2026-12-22
- A show's, movie's, episode's or book's page: Favorite, Download, Watched, Partners, Bookmarks and Delete are icons with one word each, in a row under the Play buttons. The icon is filled and coloured when it's a favorite, watched, downloaded or has a partner; a dot on Partners means someone is asking you. (Low vision keeps its big buttons with words.)
- Play, Play together and Start over are the same height.
- Play on is gone from these pages: it's the cast button at the top.

## 1.63.0 - 2026-12-22
- TV: the cover the remote is on grows by a quarter, over the ones beside it, with no outline - as on the Shield's home screen. The same for the cast and See all, and an episode's picture grows while the remote is on any of its buttons. (Low vision keeps its outline.)

## 1.62.0 - 2026-12-21
- TV: the menu at the top is in one dark oval, Home to Settings; white is where the remote is, light grey the page you're on. A show, season or episode lights Shows and a movie lights Movies, wherever it was opened from.
- TV: Play, Play together, seasons, filters and the other buttons are dark ovals that turn white where the remote is, as on the menu.
- Cast: choosing an actor shows everything they're in - movies and shows, newest first, then the single episodes they were a guest in.
- TV: Back to a page you had scrolled down goes back to where you were on it, not to its top.
- Skip intro: a button while a show's opening theme plays, for episodes whose opening Emby has found. On a TV the remote lands on it. Playing together it skips for everyone, and only whoever can control it has the button. With no vision it's the first button, and said once.
- Settings, Playback: Skip openings by themselves (off unless turned on; not while playing together).

## 1.61.2 - 2026-12-21
- Audiobooks: the next part really is downloaded once - the player no longer reads it ahead from the PC while the app fetches it onto the phone, and the next part waits until the one playing has finished loading.
- No vision: TalkBack reads the place line in Now playing when you land on it, not over and over while you stay there. Swiping up or down on it still goes forward or back 30 seconds.

## 1.61.1 - 2026-12-21
- No vision: with TalkBack, swiping up or down on the place line in Now playing goes forward or back 30 seconds, and it says where it is ("14 minutes 20 seconds of 48 minutes").
- Playing together, the status line (paused by, waiting for, playing with) is said only once it has stayed a moment - the short in-betweens (someone catching up or loading) aren't read out over what's playing unless they last.
- Android 16: what the app says ("Stopped.", skips, messages) goes through a line TalkBack reads, as Android now wants, so it keeps being read out.

## 1.61.0 - 2026-12-21
- Shows and seasons only partly described say how much - "5 percent described" - in the lists (TalkBack reads it too) and on a show's page; a season with none says "no audio description".
- Search (shows and movies) has filters under the search box: only with audio description (on each time the app opens), what to look for (shows, movies or episodes), not watched, and genre.
- No vision, a book playing: Stop comes just before Previous chapter, and Add a bookmark here and Bookmarks right after the chapter buttons.
- New with audio description: a show's new episodes are one card - the show and how many new episodes have description (the last 2 weeks); choosing it lists just those episodes. Movies stay one by one.

## 1.60.4 - 2026-12-21
- Audiobooks: a request to the PC that failed at home no longer loads the part playing again (it paused for a moment, and was half a second behind the others playing together). When the PC's address really changes, a part playing from the phone carries on; only the parts still to come move to the new address.

## 1.60.3 - 2026-12-20
- Audiobooks: one download at a time - the next part is fetched onto the phone only once the part playing has loaded its start from the PC, and a part that starts playing before it's on the phone isn't downloaded a second time alongside (on slow Wi-Fi the two at once could make it pause and skip, and slowed everyone's play together).

## 1.60.2 - 2026-12-20
- Play together: what the phone or TV does is written in the PC's log - what it tells the others, where it goes and why, when it waits for the others, speed changes, stops to load and how long they last, each book part fetched onto it and how long that took, and whether the part playing is from the phone or the PC. A TV writes what it plays the same way.

## 1.60.1 - 2026-12-20
- Audiobooks start in a second or two: the part it starts in plays straight from the PC, not after all 10 minutes of it are on the phone (half a minute for a book in Atmos, longer playing together); the next parts are still fetched onto the phone while it plays.
- Audiobooks: a book that's been upgraded (to an Atmos edition, say), or played at another quality, no longer plays the parts kept on the phone from before - they belonged to the old file (it played in stereo up to where it hadn't fetched yet).

## 1.60.0 - 2026-12-20
- Settings: Audio quality away from home - for audiobooks and listening to a show's audio description: Auto, Original, or 256 / 192 / 128 / 96 / 64 kbps. At home it's always the original sound. Auto plays the original, and one step lower for the rest of that book or show only if it keeps stopping to load (needs the PC's 2.88.0).
- Listening to a show's audio description: its own sound track as it is (Dolby too), not always made into 128 kbps.
- TV: what sound each book or video gets, and whether it goes straight on to the soundbar or is played as stereo, is written in the PC's log - and why, if a book falls back to the stereo copy.

## 1.59.2 - 2026-12-20
- Playing together: pausing (or pulling out the headphones) while it waits for the others to catch up stays paused - it could start again on the loudspeaker; if getting the room's show or book ready fails, it tries again (up to three times) instead of waiting on "getting ready" until the next one.
- Listening while the PC can't be reached: every minute is sent once it can be (some could be lost or sent twice).
- Books: a piece of a book cut off at just the wrong moment downloads again instead of getting stuck, and two downloads of the same piece can't mix it up.
- No vision: the Remove and chapter buttons beside a row are no longer silent stops for a keyboard or TV remote (they're the row's TalkBack actions).
- Video sideways: Audio and subtitles is in the buttons, as it is upright.

## 1.59.1 - 2026-12-19
- Books: a book you finish stays finished (stopping at the end saved the place once more, and the book was marked not finished).
- Playing together: invitations pop up again (since 1.58.0 they could come in quietly); a partner ask's notification stays until you answer it; a video that reloads keeps the room's sound track and subtitles.
- Downloads: one added just as the last one finished starts straight away (it could wait until the app was opened again); a download that stops for lack of space starts cleanly next time.
- TalkBack: each switch in Settings is one stop with its name and whether it's on; a tap on a playing video shows the controls and never hides them (Unlock too).
- Casting to a TV: the phone passes on only the stream and its cover, nothing else from the PC.
- Your sign-in goes only to your own server's address exactly, not to one that only starts the same.

## 1.59.0 - 2026-12-17
- Android Auto: two lines that fit - the book's name without its edition in brackets, then "Chapter 5 of 30 · 1h 2m of 17h · An Excess of Phlegm" (the chapter's name last, so only it is cut on a narrow screen). The bar is the time in the chapter.
- Chapters are named without the book's own numbering ("Chapter Five - An Excess of Phlegm" is "An Excess of Phlegm", with "Chapter 5 of 30" said by the app).

## 1.58.1 - 2026-12-17
- The player (book and video): playing together, how it's going ("Paused by you.", "Paused by Jen.", "Playing with Jen.") is said once, in place of Paused or Playing under the time left - not again under the buttons. Playing alone, just Paused or Playing.

## 1.58.0 - 2026-12-17
- Playing together: the app keeps running in the background from starting or joining until you leave - also while it waits for the others, so the sound starts on this phone the moment it starts for them (before, Android froze the app while nothing played, and it only caught up when opened again). A quiet notification says what's playing together and how it's going, with Leave.

## 1.57.1 - 2026-12-17
- Settings without sight: Downloads - what's on this phone (play or remove each), and the three download settings (remove once finished, Wi-Fi only, the next episode on Wi-Fi), as in Full vision.

## 1.57.0 - 2026-12-16
- Now playing (no vision): where it is and the time left go to the second ("1 hour 5 minutes 12 seconds in"), up to date every second - and that line isn't read out each time it changes (Play, Pause and skips say where it is).
- Playing together: a dropped connection no longer holds this phone up for up to 2 minutes - each update gives up after 5 seconds and the next one goes.

## 1.56.1 - 2026-12-16
- History and Stats without sight: in Settings, next to Titles in lists.

## 1.56.0 - 2026-12-16
- Now playing (no vision): read top to bottom - its name first, then the chapter, how it's going and where it is, and the time left (and when it ends); the buttons after that, then who's playing together.
- Playing together: one Stop - whoever controls it is asked whether it's just them or everyone; the separate Leave button is gone.

## 1.55.0 - 2026-12-16
- History (in Settings): what you played, a day at a time - each title once with its time that day; tap it for when, how long, on which device and who with. (Needs the PC's 2.80.0.)
- Stats (in Settings): a week, a month or a year, and the ones before - the time played with a chart, books, films and TV with the most played, time played together, and highlights.
- Admins: anyone's history and stats in Admin, Server.

## 1.54.5 - 2026-12-16
- Android Auto: a film's or episode's audio now has its name and poster in the car, so the car's controls stay up. They were sent only when there were subtitles - never for the audio - and the car closed its controls for something with no name. Picked in the car, its name shows straight away while the audio gets ready.
- The lock screen and the notification show the name of a video without subtitles too.

## 1.54.4 - 2026-12-15
- Android Auto: the record of what the car asks and is told starts as soon as the car looks at the app or picks something, and says the app's version.

## 1.54.3 - 2026-12-15
- TV (and phone): pressing Play no longer flashes up the small player for a moment before the full-screen player opens.
- Android Auto: what the car asks for and what the phone tells it (and any playback errors or the sound being taken) go to the PC's log while the car is connected, to find what still closes the car's controls when the audio starts.

## 1.54.2 - 2026-12-15
- Android Auto: choosing a film or episode shows it straight away ("Getting the audio ready…"), so the car's controls stay up - Pause and Stop work from the start - and the audio takes over in the same place. Before, the controls flashed and closed while the PC got the audio ready, and only the phone could pause or stop it. Switching from one to another keeps the controls up too.

## 1.54.1 - 2026-12-14
- Home: when the TV is playing something there's a Join for (a partner's, or someone else's), only the Join shows - not the TV's Now playing as well.

## 1.54.0 - 2026-12-14
- Playing together with just the audio: it starts in a few seconds wherever everyone is - the PC makes it on the go from there, instead of the whole audio being made and downloaded first. Skipping somewhere not made yet takes a few seconds. (Needs the PC's 2.77.0.)

## 1.53.0 - 2026-12-14
- Play together partners: on a show's, film's or audiobook's page, "Play together partner" asks someone to be your partner for it (it starts when they say yes - their answer card is on Home, with a notification). Whenever either of you plays it, the other gets a Join card and a notification, and joins in step without stopping it. "Keep me updated" (each chooses): your place follows your partner's, whoever is further on, whether you play together or not.
- What plays on this phone alone - a book or a film's AD too, not only a video - can be joined by your partner.
- Playing together: when someone stops it for everyone, this phone ends straight away instead of first trying to join it again.

## 1.52.1 - 2026-12-14
- Playing together: Stop says "Stop for everyone" only to whoever controls it; anyone else sees "Leave". Fixed: Stop for everyone could just leave (the others carried on) without saying so - it now stops it for everyone, or says why it couldn't.

## 1.52.0 - 2026-12-14
- Picture-in-picture on a phone: going to the home screen (or another app) while a video plays shrinks it into a small window over everything else, with Back, Play / Pause and Forward buttons. Tap it to come back full screen; closing it pauses the video (playing together, it carries on).
- Fixed: playing together, the listening screen stayed on "Loading on this device..." and never showed who joined - it now shows what's going on as it changes (it only did after leaving the app and coming back).
- The listening screen: the buttons come before the playing-together part, and the screen scrolls when it's taller than the phone (the buttons could be pushed off the bottom).

## 1.51.0 - 2026-12-14
- Audiobooks listened to while the PC couldn't be reached (a downloaded book, with no connection) now count in Audiobookshelf: the app keeps a note of the listening and sends it once the PC can be reached, and it's added as a listening session on the day it happened.

## 1.50.0 - 2026-12-14
- Playing together: the line at the top says who paused it - "Paused by Jen" - also when someone pauses just themselves (when someone else controls it), instead of still saying "Playing with" them. The others don't wait for, or go back to, someone paused just themselves. "What happened" is gone.
- The listening screen has no volume slider any more (the phone's own volume buttons do it).

## 1.49.1 - 2026-12-14
- Phone: on a film's or show's page, only the very bottom of the big picture fades into the page (it faded from halfway down); the name and details on it have a soft shadow to stay readable.

## 1.49.0 - 2026-12-14
- Pressing play again after a pause sends the place to the PC straight away, so Emby shows it playing again at once (it could take up to half a minute).

## 1.48.0 - 2026-12-14
- Fixed: a book downloaded before chapter numbers came from the PC numbered every part in its chapter list, the opening credits too. Its chapters are now numbered the same way as the rest: no number for the opening or end credits, and Chapter One is chapter 1.

## 1.47.1 - 2026-12-13
- TV: fixed the page moving up and down a little while going left or right along a row - the card the remote is on now only looks bigger, so the page stays still.

## 1.47.0 - 2026-12-13
- TV: the menu's white pill slides from one page's name to the next as the remote moves along, instead of jumping.
- TV: the show, episode or film the remote is on grows a little - only that one, over the ones beside it.

## 1.46.0 - 2026-12-13
- TV: going up to the menu, the page goes back to its top first and the menu comes down with it - it no longer lands on top of the page's buttons; the gap between them is always kept.
- TV: the menu looks like the Shield's own: soft grey words, a white pill on the one the remote is on, and a see-through pill behind the page that's open.

## 1.45.0 - 2026-12-13
- TV: the menu at the top is part of the page on every screen - it stays at the top until the page moves down, then goes up and off the screen with it (the gap between it and the buttons under it kept), and comes back at the top of the page or when the remote goes up to it. The time goes with it.
- TV: no dark band behind the menu on any screen; Home's big picture goes up behind it, as a title's picture does.
- TV: the menu's words, icons and logo have a black edge around them, so they stand out on pictures; the page that's open is shown in green, with no patch behind it.
- TV: fixed a title's picture going away when its page was scrolled far down - it now stays behind the whole page.

## 1.44.1 - 2026-12-13
- Fixed: when someone joins what a TV is already playing (Join from "Your TV is playing ..."), a TV on Emby's copy now loads a copy made for playing together, so its sound isn't behind where it says it is.

## 1.44.0 - 2026-12-13
- Fixed: a TV set up with the PC's home address got Emby's converted copy instead of the film's own file - so its sound could be a second or two behind where it said it was, and a phone playing together with it was that much early. The PC now decides "at home" by where the request comes from, so the TV plays the file itself.
- Playing together: "Line up with the TV" (listening with the phone's microphone) is gone. "This phone's timing with the TV" (by hand) and the TV's sound delay stay.

## 1.43.0 - 2026-12-13
- A show's, movie's or episode's page: its picture runs to the top of the screen, with Back, Search and Play on sitting right on it (no bar); they scroll away with the page.
- The film's or show's own logo (its title lettering) in place of its name, when it has one - on the phone and the TV.

## 1.42.0 - 2026-12-13
Playing together:
- **Only the one who started it controls it** (on any of their devices): Play, Pause, skips, the next episode, the speed and Stop for everyone. They can let someone else too, from "Who can control it" under the people - this time, or always. Settings, Playback: "Who can control playing together" keeps the people always let. For anyone else, Pause pauses just them and Play catches them up; Stop leaves. If the one who started it leaves, the one who has been in it longest controls it.
- **Starting it from something already playing doesn't pause it** (or load it again): it carries on, and whoever joins loads a little ahead and starts as it gets there. Also from Play together in the phone's player.
- **Starts land together**: each phone and TV learns how long it takes to really get going after being told to play, and is told that much early - at the start, after a pause and after a skip.
- **A TV never plays a touch faster or slower** to keep in step (its picture runs at the film's own frame rate, and sound passed to the soundbar can't be) - it waits or the room follows it.
- **Away from home: calmer timing** - nothing is done about less than half a second, so a connection's ups and downs don't keep changing the speed. At home it keeps as close as before.
- Needs the PC's 2.71.0.

## 1.41.0 - 2026-12-13
- Phone: a show's, movie's or episode's page has its bar at the top of the page, above the picture - it no longer covers the picture, and it scrolls away with the page (scroll back up to reach it). It has just Back, Search and Play on - no "AD Player".

## 1.40.0 - 2026-12-13
TV:
- Back while a video plays stops it (it used to hide the buttons first).
- The player's buttons show only once the picture is there (not over a black screen as if it were playing).
- The remote starts on the time bar: Left and Right skip, OK plays or pauses; Down reaches the buttons.
- The buttons at the bottom fade in over the picture - no line across.
- Paused, the buttons and time bar go away after a few seconds too.
- The highlight is just its outline, without the haze over what it's on.
- The menu at the top is in the middle of the screen, with the time on the right; on a title's page (where Play is) it stays showing.
- A title's page has its picture over the whole screen, not faded away at the bottom.

## 1.39.0 - 2026-12-13
- **At home, videos play from the film's own file**, like Emby's and Moonfin's apps: nothing converted on the PC, the full picture and sound, and skipping back or ahead is near instant. The audio description track (or the one chosen in Audio and subtitles) is picked inside the file. With Auto at home, or Original anywhere.
- Away from home, or a file this phone or TV can't play as it is (its picture, picture subtitles, interlaced TV recordings), Emby converts it as before. If a file doesn't play or keeps stopping, the app switches to a converted copy by itself.
- Fixed: at high quality the video could stall - what already played filled the memory set aside, and nothing more was loaded. What already played is now kept for 15 seconds, and loading never stops with less than 4 seconds ready.
- Needs the PC's 2.70.0.

## 1.38.0 - 2026-12-12
- Faster: the app is now built with Android's code optimizer, so screens and menus draw quicker, most of all on a TV. Nothing else changes - if anything misbehaves after this update, 1.37.0 is the same app without it.

## 1.37.0 - 2026-12-12
- Fixed: Audio and subtitles opened twice while a video played (two boxes on top of each other, on a TV and in the sighted layout).
- Audio and subtitles opens at once: a title's sound tracks and subtitles are fetched when its video starts.
- Menus open quicker the first time: Android can now compile the app's screens ahead of time.
- TV: the highlight's outline no longer cuts into menu choices or card titles (they're kept in from the edges); the player's Settings menu lists its actions without empty round markers.
- TV: sharper pictures on the cards (with the PC's 2.69.1, which fixes blurry pictures in every app).

## 1.36.0 - 2026-12-11
- **Video quality: many more choices**, by picture size and bitrate - 4K (200 down to 40 Mbps), 1080p (60 down to 4 Mbps), 720p, 480p, 360p, 240p and 144p (it was 8 Mbps down to 1). Chosen in Settings, Playback, or while playing; kept on this phone or TV.
- **Original**: the file as it is, when this phone or TV can play it; otherwise made at the file's own size and bitrate.
- **Auto at home starts at 1080p, 20 Mbps** (it was 6), and steps down by itself if the video stalls; away from home it starts at the PC's setting, as before.
- A 4K choice on a film that isn't 4K plays it at its own size. A choice made before this update carries over (High 8 is now 1080p - 8 Mbps).
- Needs the PC's 2.69.0.

## 1.35.0 - 2026-12-11
- **Shows and movies start with: audio description (when they have it) or the usual sound track** - in Settings, Audio description (no vision: Sound, under You). Before, the phone always started with audio description. A sound track chosen for a title in Audio and subtitles still comes first.
- **Sound language**: play in a chosen language when the show or movie has it (English, Spanish, French and others), even when it isn't the one it starts with. With audio description chosen: audio description in that language, then the usual sound track in that language, then audio description in any language. "As the movie or show has it" is as before.
- Both are kept on the PC for each person, so the web page and the iPhone have the same. Casting, sending to a TV and playing together follow them too (playing together: everyone starts with the sound track of the one who started it).
- Needs the PC's 2.68.0.

## 1.34.1 - 2026-12-11
- **Leaving home with the app open now moves to the away address by itself.** Before, the app kept using the home address until it was closed and opened again (Android can keep a fading Wi-Fi for a while without saying the network changed). Now: if the home address doesn't answer within a few seconds, the app moves to the address typed in at once and tries again there; it also checks again when the Wi-Fi is lost, and every 30 seconds while at home. Playing carries on at the new address.

## 1.34.0 - 2026-12-09
- **Titles in lists** (no vision; on the home screen under You): choose what a book, show or movie in a list has - its TalkBack actions and the buttons under it. Books: About it, Play together, Start over, Chapters, Bookmarks, Download, Mark as finished, Delete. Shows and movies: About it, Play together, Start over, Mark as watched, Download, Favorite, Ask for audio description, Delete. It's kept on the PC for each person, so the web page and the iPhone have the same. Until it's changed, a title has what it had (plus About it).
- **Choosing a title starts it, or opens its About page** - chosen separately for books and for shows and movies.
- **About page** for a movie, show, episode or book: what it is, read top to bottom - a show's seasons and episodes, rating, kind, whether it has audio description, the synopsis, who's in it and who directed it; a book's author, narrator, series, length, how far she's got, its description, kind and publisher - then every button for it, Delete included for those allowed to.
- Books can be marked as finished (or not finished - it starts again from the beginning).
- Needs the PC's 2.67.0.

## 1.33.2 - 2026-12-09
- **Delete only where something is opened**, never on the lists: on a book's page (and in the open book's Settings), at the top of an author's or a series' page, on a show's or movie's page, and at the top of a season. Lists of books, authors, series, shows and episodes no longer have it.

## 1.33.1 - 2026-12-09
- Delete… is also on an author's and a series' own row (and card): it deletes the whole series, or everything by that author, after the same confirm. Before, it was only on a book's own page. Needs the PC's 2.66.1.

## 1.33.0 - 2026-12-08
- Video says which version of the app is playing it, so the PC's log of how each player's video is timed can tell an up-to-date TV or phone from an older one (playing together needs 1.31.0 or later on every player).

## 1.32.0 - 2026-12-08
- **Delete, for those allowed to.** Shows and movies for someone Emby lets delete (a movie, an episode, a whole season or a whole show); books for someone Audiobookshelf lets delete (a book, a whole series, or everything by an author). "Delete…" is on the item's page and among a row's choices (a TalkBack action with no vision). It first asks what to delete, with how many episodes or books each choice is, then asks once more, naming it, before anything goes. The files are removed from the drive. Needs the PC's 2.65.0.

## 1.31.0 - 2026-12-08
- **Playing together stays in step after a jump or a join.** Video for playing together is now made by the PC from exactly the place asked for, so a player can't end up a second or two off while thinking it's in step. On a TV, "Play together" while a video plays loads it again this way (the others wait a moment). Needs the PC's 2.64.0.
- **This phone's timing with the TV takes effect at once** - the phone goes straight to its new place instead of easing there over about 20 seconds.
- Line up with the TV only says what it heard (and notes it in the PC's log); it doesn't change anything for now.
- A TV's sound delay is at most 0.3 seconds, and changing it no longer makes the TV jump.
- A TV that sends Dolby to the soundbar leads for books too, not only video.
- The 0.2-second Bluetooth headphone allowance only counts when the sound is actually going to Bluetooth (Android 13 and later), not just when something Bluetooth is connected.

## 1.30.0 - 2026-12-08
- **Listen together while a book plays.** "Play together" on the book's playing screen, on the TV and on the phone: it pauses where you are and asks who to invite, and when they join it starts again by itself, in step, from that place (at the speed you were listening at). While listening together, the same button is "Invite people".
- **Take a book with you from the TV.** On the TV, the invite list has "You - on your phone": your phone joins at the same place, then choose Leave on the TV and the phone carries on with the book - as with a movie or show.

## 1.29.0 - 2026-12-08
- **Line up with the TV moves the phone, not the TV.** The phone listens to the TV for 10 seconds (its own sound off), then to itself for 6 seconds, and moves itself earlier or later so the two are heard together. Both are heard through the same microphone, so the phone's own timing doesn't get in the way. A move of more than 0.4 seconds is asked first. The TV isn't changed.
- **This phone's timing with the TV**, in the player's settings while playing together: earlier or later by 0.1 or half a second, or back to as it was. It's kept on the phone for that TV.
- Needs the PC's 2.63.1 for the log.

## 1.28.0 - 2026-12-08
- **Playing together with a TV that sends Dolby to the soundbar.** That sound can't be played a touch faster or slower, so the TV couldn't keep in step and could stay up to a second off. Now everyone follows the TV: the phones even out to it, and a phone more than a second behind goes to where the TV is. The TV keeps its Dolby 5.1.
- Line up with the TV looks up to 4 seconds either way (it used to be 1.5).
- Needs the PC's 2.63.0, on the TV and the phones.

## 1.27.1 - 2026-12-08
- **Line up with the TV is more careful.** It listens for 10 seconds, and only uses what it heard when the first and second half agree (music with a steady beat can match the wrong moment). It checks the microphone's own timing against a second clock, because some phones count it from somewhere else. A change of more than 0.4 seconds is asked first ("Use 1.18 seconds?"). What it heard goes to the PC's log, used or not.
- When a TV's sound delay changes by more than a quarter of a second, the TV goes straight to its new place. It no longer spends most of a minute getting there, which was heard as a growing echo.
- Playing together keeps everyone closer: a gap of 0.05 seconds is now evened out, where it used to be 0.1 seconds, which can be heard as an echo in the same room.
- Needs the PC's 2.62.1 for the log.

## 1.27.0 - 2026-12-08
- **Playing together with a TV whose sound comes late.** A TV whose sound goes through a surround system (or passes 5.1 straight through) is heard a little after the phones. Each TV now has a sound delay and plays that much ahead, so everyone hears the same word at the same time.
- **Line up with the TV.** On the phone, while playing together with a TV, the player's settings have "Line up with the TV": the phone turns its own sound off, listens to the TV for about 6 seconds, works out how late the TV's sound is and sets it. The first time, it asks to use the microphone. Keep the room quiet while it listens.
- On the TV: Settings → Playback (and the player's settings) has "Sound delay (playing together)" to set it by hand. It's kept on the PC by the TV's name, and can be set on the web page too.
- Needs the PC's 2.62.0.

## 1.26.0 - 2026-12-07
- No vision: laid out like the iPhone. Each show, season, episode, movie and book is one TalkBack stop that plays it (or opens its seasons or episodes). Its other choices - Play together, Start over, Mark as watched, favorites, Ask for audio description, Chapters, Bookmarks, Download - are TalkBack actions on it (swipe up or down, or the actions menu). The buttons stay on the screen for anyone looking.
- No vision: a list you open is a screen of its own, with Back first (Back on the phone too); Home is Play on, what to play, search and the lists, what's in progress, then You.
- "1 season" and "1 episode", not "1 seasons".

## 1.25.1 - 2026-12-06
- Audiobook chapters: the chapter lists you look at (on the book's page and while it plays) number the chapters by their own number too - the opening and end credits have no number, so "Chapter One" is 1.

## 1.25.0 - 2026-12-06
- **Audiobook chapters.** The opening and end credits aren't counted as chapters any more: the book's first real chapter is Chapter 1, and the credits are said by name ("Opening credits") - on the playing screen, in the chapter list, on the lock screen and in Android Auto. Needs the PC's 2.55.0 (with an older PC it numbers every part, as before).

## 1.24.0 - 2026-12-06
- **Back to the season.** While an episode plays, "Back to <show>, Season <n>" (at the top of Now playing when listening; the phone's Back does the same, also from the video player) opens that season's episodes with the one playing picked out, and it carries on playing. Listening, an episode that finishes or is stopped leaves you on its season's episodes.
- **Watched.** "Mark as watched" / "Mark as not watched" on episodes and movies in the lists, and on a season for all its episodes. Stopping in the last tenth of an episode or movie (the end credits) marks it watched, as Emby does (the PC's 2.53.0 does this for every player).
- **Play together while playing.** "Play together" on the playing screen (and in the video player) while you play alone on the phone: it carries on from where you are and asks who to invite.
- Needs the PC's 2.53.0.

## 1.23.1 - 2026-12-05
- Played from a phone on a TV: it plays as the person who sent it, not as whoever is signed in on the TV - the place, watched, the next episode and "Continue watching" are that person's, and the TV's own person's account isn't touched (their phone isn't told the TV is playing either). Once it's stopped, or the TV's person starts something themselves, it's theirs again. Needs the PC's 2.50.1.

## 1.23.0 - 2026-12-05
- **Play from a phone to the AD Player on a TV.** A TV with the AD Player on it is listed once under Play on, as "<TV> – AD Player" (its Emby, Cast and DLNA entries are left off). Choosing it, the AD Player opens on the TV by itself, full screen, and plays it there - never in Emby; the phone is its remote (pause, skip, sound track, subtitles, volume, next episode). Audiobooks can be sent to it too.
- On the TV: a small service keeps it ready from when the TV is turned on. Once, allow "Display over other apps" for the AD Player (Settings, "Play from a phone" on the TV shows whether it's on).
- **5.1 on a TV.** Videos on a TV now play the sound track in 5.1 (the AD track as it is in the file), passed on to the soundbar; phones stay stereo. Needs the PC's 2.50.0.

## 1.22.1 - 2026-12-04
- Play together: joining even a third of a second behind the others now makes the one jump to them (before, under a second and a half was caught up slowly, with an echo at the start). Needs the PC's 2.49.2.

## 1.22.0 - 2026-12-04
- **Play together: joining in one go.** Joining while the others are playing, the phone goes a little ahead of them (by how long loading takes it - longer on mobile data) and starts right as they get there, instead of jumping two or three times and landing behind each time (the echo at the start).
- Play together: the ping is only sent once it has been measured (the PC's log showed a made-up 150 ms before).

## 1.21.0 - 2026-12-04
- **Admin: the Library** (Settings, Admin - for the PC's admins), as the app's own screens:
  - Every movie and show, with search, With AD / Missing AD, Movies / TV, and four orders.
  - A movie: its details and AD, Search AudioVault and Screen Lounge (pick a version to download), redo with the saved AD file, describe with AI, remove an AD track that has no description, redo or delete AI AD, allow stereo.
  - A show: each season and its episodes - get AD from Dropbox, redo with the saved file, describe with AI, remove the AD track - for one episode or all without AD; search AudioVault for a season or the whole show; the show's Dropbox link (paste it, or find it on Screen Lounge).
  - Unfinished downloads, the AD sync check (start, pause, fix), Redo for 5.1 AD and Recorded TV.
- The admin screens can now have text boxes and tick lists, so the rest of the admin (Settings) comes with the PC's own update.

## 1.20.0 - 2026-12-04
- **More of the admin in the app** (Settings, Admin - for the PC's admins), still as the app's own screens. Admin opens a menu:
  - **Status and queue**, as before.
  - **Waiting lists:** AudioVault (with Download now and Remove), what was downloaded today, the Episode waitlist and the files waiting for a 5.1 copy (process in stereo, or take off the list).
  - **Issues:** downloads waiting for your approval (pick the video they go with, or reject), AudioVault matches that didn't fit, and files that failed (try again).
  - **History:** everything processed, with search, Movies / TV / Recorded TV, done or failed, newest, oldest or by name; Reprocess or Try again.
  - **Worker PCs:** what each is doing; pause, resume, wake, give back, and its settings.
  - **Requests** from the AD Player: look again or remove.
  - **Log and status:** the live log, recent problems, the last backup (and Back up now) and the web addresses.
- The PC describes each section and the app draws it, so later parts of the admin come to the app with the PC's own updates.

## 1.19.0 - 2026-12-04
- **Admin in the app:** someone set as an admin on the PC (Settings on the PC, AD Player: Admins) gets **Admin** in Settings - the PC app's status and queue as the app's own screen, not a web page:
  - What it's doing and how far, the scanner, today's AudioVault count, and a warning when the last backup didn't save.
  - Start, Stop, Stop after the current file, switch auto-scan, and restart the app on the PC.
  - The queue: cancel, remove, run again, and move to the top, up or down.
  - It works at home and away, with the sign-in the app already has.
- Needs the PC on the new Rust version of the app (the Python version doesn't offer it, so Admin doesn't show).

## 1.18.0 - 2026-12-04
- **Play together keeps everyone closer in step:**
  - Starting, and going on after a pause, a skip or a wait: every phone gets ready at the same place and starts at the same moment, which the PC sets a moment ahead so every phone has heard it. Before, each phone started when it next asked, up to a second apart.
  - The phone works out the PC's clock from its quickest beats, so it knows where the others are at any moment and checks itself four times a second.
  - Differences under a tenth of a second are left alone. Up to a second is evened out by playing 1% to 3% faster or slower until it's within three hundredths of a second - the voices sound the same. A phone that was behind now catches up this way too.
  - More than a second ahead: it waits for the others and goes again right when they reach it.
  - Each person's ping shows by their name in Play together.
- **Play together - sound track and subtitles:** Audio and subtitles works while playing a video together. This phone loads again with the new choice; the others wait for it, then everyone goes on at the same moment.
- Needs the PC on version 2.48.79 or newer for the new timing; with an older PC it keeps in step the old way.

## 1.17.1 - 2026-12-03
- **Fixed:** a Cast device or a TV with DLNA chosen under Play on was forgotten when the app was opened again (the phone finds them a few seconds after the app opens, and the app had already moved on to another TV). It is chosen again as soon as it turns up.

## 1.17.0 - 2026-12-03
- **TVs with DLNA, wherever the phone is:** most smart TVs (Samsung, LG, Sony, Philips and others) on the network the phone is on now show up under Play on (their name, then "(DLNA)"), at home or at someone else's house. A show or movie plays there with audio description, and an audiobook plays there too.
  - The PC makes the stream and the phone passes it on to the TV, so the TV never has to reach the PC. Keep the phone on the same Wi-Fi as the TV while it plays (a notification shows while it does; it carries on with the screen off).
  - When the video is bigger than the phone's video quality setting (or in a format a TV may not play), the PC makes it smaller on the way.
  - The phone is the remote: play, pause, back and forward, next episode or chapter, Stop and the TV's own volume. Your place is saved every 30 seconds and when you pause or stop, and an episode that finishes goes on to the next one.
  - A TV the PC already lists at home stays the PC's (it plays from the PC directly).
  - Needs the PC on version 2.48.63 or newer.

## 1.16.0 - 2026-12-03
- **Google Cast:** a Chromecast or Google TV on the network the phone is on - at home, or at someone else's house - shows up under Play on (its name, then "(Cast)"). A show or movie plays there with audio description, and an audiobook plays there too.
  - The Cast device gets the video or book straight from the PC; the phone is its remote: play, pause, back and forward, next episode or chapter, Stop and the Cast device's own volume.
  - Your place is saved every 30 seconds and when you pause or stop, and an episode that finishes goes on to the next one.
  - Needs the PC on version 2.48.62 or newer.

## 1.15.1 - 2026-12-02
- **Google TV and Android TV - audiobooks (and the audio description on its own):** the player has its own TV layout, with every button on the screen and reachable with the remote's arrows. It starts on Play / Pause; under it are Chapters, Bookmarks, Speed, Sleep timer, From the beginning and Close the player (Back closes it too, and it keeps playing). The volume slider and Play on aren't on a TV any more - the TV's own remote does the volume.

## 1.15.0 - 2026-12-02
- **Dolby and DTS sound plays in the app itself:** audiobooks (and anything else) with Dolby Digital, Dolby Digital Plus, Atmos, DTS or TrueHD sound play on the phone, in Android Auto and on Google TV / Android TV, without the PC turning it into stereo first.
  - On a phone and in the car it plays as 5.1 that the phone mixes down to its speakers or headphones.
  - On a TV it goes straight to the soundbar or receiver when that takes it (Atmos stays Atmos), and is played by the app when it doesn't.
  - A book in Dolby sound is downloaded for later as it is, too.
  - If a book's own sound still won't play on a device, it carries on with the PC's stereo copy, from the same place.

## 1.14.7 - 2026-12-02
- **Audiobooks:** a book whose sound is 5.1 Dolby (E-AC-3 or Atmos in an m4b) plays - on the phone and in Android Auto. Phones can't play Dolby sound, so it stopped with an error; the PC now sends such a book as stereo MP3 in 10-minute pieces, and Download for later downloads those pieces (a fraction of the size, too).
- A book downloaded before this that has sound the phone can't play carries on from the PC instead, where it left off, with a note to download it again.

## 1.14.6 - 2026-11-25
- **Google TV and Android TV:**
  - A show's or movie's page shows its big picture from the top, much bigger, and the menu never covers it: when the menu comes down, the page moves down with it.
  - An episode's page shows the show's big picture (an episode's own picture is usually small and blurry on a TV).
  - Moving along the buttons on a page no longer moves the page up and down.
  - In the player, Continue on a phone is now Play together, and it pauses the video while you choose who to invite. It starts again by itself when they join, or press Play to start now.
- **Playing together:**
  - On your own (nobody else has joined, or they've all left), Stop just stops - it doesn't ask about stopping for everyone.
  - An invitation shows as a notification on the phone, with the app open too, and the app checks for invitations every 10 seconds while it's in the background (it used to be every 30). Once Android has closed the app, invitations show when it's opened again.

## 1.14.5 - 2026-11-25
- **Google TV and Android TV:**
  - The menu at the top floats over the page: on Home and on a show's or movie's page the big picture goes right up under it, instead of being cut off below it.
  - The buttons on a show's or movie's page are all the same height (Play was taller than the rest).
  - In the player, Play / Pause is in the row of buttons at the bottom, where the remote starts. The skip back and forward buttons are gone, and so is Full screen (a TV is always full screen).
  - No Play on (cast) buttons on a TV: not in the menu, on a page, in the player or in Settings.

## 1.14.4 - 2026-11-24
- **Server settings:** whoever runs the AD Player Server (its admins, and the people picked in its Settings) has a Server settings card in Settings. It opens the server's own page inside the app - AD files, the queue, people and the settings - already signed in.

## 1.14.3 - 2026-11-24
- **The bar at the top** stays a floating glass bar as you scroll, as on the web page, with no black strip behind it - on Home and on a show's or movie's page, where it now floats over the big picture.

## 1.14.2 - 2026-11-24
- **Google TV and Android TV, made for the remote:**
  - The menu at the top slides away while you're on a page, so the page has the whole screen. Up from the top of a page, or Back, brings it back (and the page goes back to its very top).
  - Opening a page puts you on its first button (Play or Resume). Back puts you on the card you opened it from.
  - Every part of a page can be reached: Down goes all the way to the bottom (what it's about, the details, the cast, a book's About), and Up all the way back to the big picture at the top.
  - Each row remembers where you were in it. "See all" is a card at the end of each row. On Shows and Movies the name and the chips scroll away with the posters, and Sort and filter is at the end of the chips.
  - In the player, Back first hides the buttons, then stops the video.
  - The outline on what the remote is on shows on white buttons too, and lists start on the current choice.

## 1.14.1 - 2026-11-23
- **Google TV and Android TV:** the menu is along the top (Home, Shows, Movies, Books, Search, Settings, and Play on), like the web page on a computer, instead of down the side.
- **Size on the TV:** everything is smaller on a TV now, and Settings, Screen and size has "Size on this TV" (Small, Medium, Large, Larger) to make it just right. It's kept on that TV only.
- **Back on the TV's remote** stops the video and goes back to the page (while playing together it asks first, like Stop). The Lock button isn't on the TV any more (the remote couldn't unlock it), and the remote's arrows don't get stuck on the position bar.
- **Fixes:** play together ends properly when the sign-in runs out (it kept trying every second); TalkBack no longer reads the small player's clock over and over; a Join from a notification isn't done again when the phone is turned; "Settings" fits in the tabs with big text; the remote starts on the page's own menu item after the player closes.

## 1.14.0 - 2026-11-23
- **Settings** (with a gear) instead of You, in the tabs at the bottom and in the TV's side menu.
- **A movie's, show's or episode's page:** just the big picture at the top (no cover on the left), fading to black so the words on it are easy to read. An episode's picture is the one from that episode, and its show and its season and episode are bold, like its name, with no title line above.

## 1.13.0 - 2026-11-23
- **Google TV and Android TV:** AD Player is on the TV's home screen. A menu down the side (Home, Search, Shows, Movies, Books, You), a white outline on whatever the remote is on, and the remote in the player: OK plays and pauses, left goes back 10 seconds, right ahead 30, up shows the buttons.
- **Your TV, on your phone:** while the TV plays something signed in as you, your phone shows "Your TV is playing ... - Join". Join plays it on the phone in step with the TV, which carries on for everyone (to step away and keep watching or listening). Needs the PC's app 2.45.0.
- **Continue on a phone** (on the TV): playing together starts without stopping the TV, and it's sent to your phone or anyone else who can sign in.
- **Play together:** choose who to invite (people who can sign in to the player). They see the invitation with Join and Not now, and a notification when the app is in the background. While playing together, a line says what's going on (waiting for someone to load, who paused, who lost connection), with what each person's phone is doing and what happened lately.
- **Stats for nerds:** a button in the video player shows how it's played - the picture's size, dropped frames, the connection, how much is loaded ahead, and from the PC whether the video and sound are copied or remade, and why.
- **Play on:** the TVs used last come first. Chromecast / Google TV and Apple TV (AirPlay) are listed (an Apple TV that asks is paired once with the code it shows). Needs the PC's app 2.44.0.
- Posters without the AD mark have no audio description (no "No AD" label any more).

## 1.12.0 - 2026-11-23
- **Looks like the web page:** the same home with the big picture at the top, rows of posters, and Home, Shows, Movies, Books and You along the bottom. Show, movie and book pages, the library pages with Sort and filter, and You (settings) are laid out like the web page too.
- **How you see the screen**, as on the web page: the first sign-in asks once, and it can be changed any time under You. It's kept on the PC, so it's the same everywhere you sign in (needs the PC's app 2.31.0).
  - **No vision:** the audio-only layout made for TalkBack.
  - **Low vision:** big text and buttons, thick outlines, and a dark, light or yellow-on-black screen. Screen is at the top beside Search. Under You: text size (Normal, Large, Larger, Largest), the screen, and switches to show the video, add an extra-thick outline on what's selected, turn off moving animations, and show posters and covers. A show's or movie's page has its words on a plain background and one button a line.
  - **Full vision:** the poster layout.
- **While playing:** a bar at the bottom with Stop, back 10 seconds, Play / Pause, forward 30 seconds, Next, and **Audio and subtitles** (pick the sound track and subtitles of a video, on the phone or the TV).
- The video player's buttons are laid out like the web page's.

## 1.11.0 - 2026-11-19
- **Safer sign-in at home:** the app only uses the PC's home address once it has proved it's your PC, with a secret key the phone got when you signed in (needs the PC's app 2.30.4). Your sign-in is never sent to an address that hasn't proved it, and never follows a redirect. An address typed without http:// or https:// uses https unless it's on the home network. The sign-in isn't copied to a backup or a new phone.
- **Sign-in:** a **Show password** box, and the phone's password manager can fill in your user name and password.
- **Downloads** wait out a busy or restarting PC and carry on where they stopped. New setting **Download on Wi-Fi only** (on to start). The app says when there isn't enough space on the phone.
- **TalkBack** says "Playing" or "Paused" after Play or Pause, and how a download is going (getting ready, 25, 50, 75 percent, downloaded). The filter switches say if they're on or off, the chosen sort or filter is read as selected, "Sort By" and "Filters" are headings, and the filters say "Loading…" while their choices come.
- **Large text:** rows of buttons wrap onto the next line, and Audiobooks, Shows and Movies are no longer cut short.
- **While browsing**, a small bar shows what's playing, with its picture and Play / Pause.
- **Pull down** on Home or a library to bring it up to date.
- **Outside controls:** a stop from Hey Google, the headset, the car or the notification saves your place. Previous and next there are 30 seconds back and forward; chapters and episodes are chosen in the app. After a restart, Play on the headset or in the car carries on with the last book or audio description. "Hey Google, play ... on AD Player" works.
- **Play together:** headphones out pauses for everyone. A phone that lost the PC joins again by itself, at the same place as the others. Stop asks "Stop for everyone?" first.
- **The soundtrack** is only played when playing together or when you chose one without audio description, and the app says so.
- **Android Auto:** pictures, Continue loads faster, lists look right, and an empty list says why.
- **Updates:** a rebuilt version reaches the phone too, the download is checked before it installs, and Install is greyed out while it downloads.
- Ready for a new signing key: the update installs over the old app as usual.

## 1.10.0 - 2026-11-06
- **Play together** is a button beside each Play (episodes, movies, books, and on a show's, movie's or book's page) instead of a switch. With a TV chosen, Play together moves to the phone by itself. The headphone delay stays in Settings.
- The library **filters** have their Genre, Parental rating and Year choices again (the PC now collects them from the library itself - needs the PC's app 2.26.0).
- An episode or movie without audio description plays its soundtrack on the phone.

## 1.9.0 - 2026-11-04
- **Updates:** when a new version is on GitHub, Home shows "Version … is ready" with what's new and an **Install** button (the phone asks once to allow installing from AD Player). Settings shows the app's version and can check by hand.
- **Downloads tidy themselves** (Settings, both off to start): **Remove downloads once finished**, and **Download the next episode on Wi-Fi** when a downloaded episode ends.

## 1.8.1 - 2026-11-04
- The side menu showed Audiobooks twice; now once (and not at all when Audiobooks is hidden on the PC).

## 1.8.0 - 2026-11-04
- Movies and TV shows: **Sort** (title, date added, date played, release date, year, runtime, critic rating, community rating, parental rating, plays, random - tap again to flip the order) and **Filter** (played / unplayed / in progress, favorites, has audio description, genre, parental rating, year). Each library remembers its own.
- Home: **Audiobooks** under My Media, and a **Latest Audiobooks** row.
- Libraries hidden on the PC (Settings, AD Player, "Libraries the player hides") no longer show.
- The new round AD logo as the app icon, filling the circle.

## 1.7.0 - 2026-11-04
- Android Auto: tabs **Continue** (books, shows and movies together, most recent first), **Recent** (the newest books, episodes and movies), **Libraries** (Audiobooks, Shows, Movies) and **Downloads**, each with an icon; posters for shows and movies.
- A book or the audio description pauses while the car's navigation speaks, and carries on after.
- The app icon fills the circle in Android Auto and on round home screens.

## 1.6.0 - 2026-11-03
- Android Auto audiobooks: **back 30 s**, **forward 30 s**, **Stop** and **Add a bookmark** buttons; previous / next chapter on the skip buttons.
- The car shows the book's title, then the chapter (number and name) and the time played of the whole book; the bar runs through the chapter.
- Bookmarks from the car are named by themselves (the chapter and the time).
- Pause in the car now shows as paused and the time stops.

## 1.5.0 - 2026-11-02
- Downloads show what's happening: the PC making the file (copying or converting), how much is done, the size, the speed in Mbps and the time left; why a download is paused or failed.
- The app downloads by itself (Android 17's downloader couldn't reach the PC at home): straight from the PC on the home Wi-Fi, through the web address away, carrying on where it stopped and moving over when the network changes, with a notification while it works.

## 1.4.0 - 2026-11-02
- Audiobook bookmarks (Audiobookshelf's own): add one where you are, list them, jump to one, rename, remove.
- Saved places: the newest one wins (the phone and the PC are compared); places saved with no connection are sent when it's back.

## 1.3.0 - 2026-10-30
- An audio player like Emby's; book and episode pages; in a season the picture plays and the words open the page; downloads play from the phone straight away.
- Play together: Stop stops everyone; nobody is skipped ahead (the others wait); the listener's audio is on the phone before it starts; after a skip it waits until every phone has caught up.
- Books are fetched a piece at a time, so they start quickly.

## 1.2.0 - 2026-10-29
- Looks and works like the Emby app for people who watch the video: home, libraries, show / season / movie pages, search, and a video player with Emby's controls (also sideways).

## 1.1.0 - 2026-10-29
- Download for later, with a choice of video quality (original, medium or small); stopping a download tells the PC to stop and delete its copy.
- Android Auto (audio description and audiobooks only).
- Headphone delay setting, and join links for Play together.

## 1.0.0 - 2026-10-29
- First version: sign in, play the audio description or the video on the phone or a TV, Play together, playback speed.
- Steadier on phone networks; connects straight to the PC on the home Wi-Fi.

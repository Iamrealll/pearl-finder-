# Pearl Finder (Fabric 1.21.11, client side)

Draws the path of ender pearls in flight and marks the landing spot.
The marker stays for 5 seconds.

## Build
Install JDK 21, then run `gradlew.bat build` (Windows) or `./gradlew build`.
Use the jar in build/libs without "-sources". Put it in mods/ with Fabric API.

## Server opt-out
A server turns the mod off by sending an empty plugin message on the channel
`pearlfinder:opt_out` after the player joins and registers the channel.

## Note
Many servers ban trajectory mods. Check the rules before using it.

## Colors
Press O in game to change the trail and aura colors (rebind in Controls).

#!/usr/bin/env bash
# Mac / Linux launcher for the Aurora MP3 player.
#
# Layout:
#   src/Mp3Player.java      source
#   lib/jlayer-1.0.1.jar    MP3 decoder library
#   songs/*.mp3             the playlist
#   build/                  compiled .class files (created here)
#
# On Unix, classpath entries are joined with ":".
set -e
cd "$(dirname "$0")"          # run from the project root so songs/ resolves

mkdir -p build
echo "Compiling..."
javac -cp "lib/jlayer-1.0.1.jar" -d build src/Mp3Player.java

echo "Starting player..."
java -cp "build:lib/jlayer-1.0.1.jar" Mp3Player

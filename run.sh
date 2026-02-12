#!/bin/bash

# BitTorrent Client Debug Launcher for Unix-like systems

echo "=========================================="
echo "  BitTorrent Client - One-Click Start"
echo "=========================================="

echo "[1/3] Checking environment..."
java -version > /dev/null 2>&1 || { echo "[ERROR] Java not found. Install JDK 17+."; exit 1; }
javac -version > /dev/null 2>&1 || { echo "[ERROR] javac not found. Install JDK 17+."; exit 1; }

echo "[2/3] Compiling source code..."
rm -rf bin
mkdir -p bin
javac -d bin src/main/java/com/bittorrent/util/*.java \
             src/main/java/com/bittorrent/torrent/*.java \
             src/main/java/com/bittorrent/piece/*.java \
             src/main/java/com/bittorrent/io/*.java \
             src/main/java/com/bittorrent/peer/*.java \
             src/main/java/com/bittorrent/state/*.java \
             src/main/java/com/bittorrent/ui/*.java \
             src/main/java/com/bittorrent/tracker/*.java \
             src/main/java/com/bittorrent/client/Client.java \
             src/main/java/com/bittorrent/Main.java

if [ $? -ne 0 ]; then
    echo ""
    echo "[ERROR] Compilation failed."
    exit 1
fi

echo "[3/3] Starting Graphical Interface..."
java -cp bin com.bittorrent.Main "$@"

if [ $? -ne 0 ]; then
    echo ""
    echo "[INFO] Application exited with error code: $?"
fi

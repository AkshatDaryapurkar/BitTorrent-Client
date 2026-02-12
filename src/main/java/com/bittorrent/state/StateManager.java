package com.bittorrent.state;

import com.bittorrent.torrent.TorrentMetadata;
import java.io.*;
import java.util.BitSet;

public class StateManager {
    private final File stateFile;
    private final TorrentMetadata metadata;

    public StateManager(TorrentMetadata metadata, File downloadDir) {
        this.metadata = metadata;
        // Create a state filename based on the torrent name or hash to avoid collisions
        // Using a simple name for now: .<name>.state
        String filename = "." + metadata.getName() + ".state";
        this.stateFile = new File(downloadDir, filename);
    }

    public synchronized void saveState(BitSet completedPieces) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(stateFile))) {
            oos.writeObject(completedPieces);
            System.out.println("State saved to " + stateFile.getAbsolutePath());
        } catch (IOException e) {
            System.err.println("Failed to save state: " + e.getMessage());
        }
    }

    public synchronized BitSet loadState() {
        if (!stateFile.exists()) {
            return new BitSet(metadata.getPieces().length / 20); // Return empty if no state
        }

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(stateFile))) {
            BitSet completed = (BitSet) ois.readObject();
            System.out.println("State loaded from " + stateFile.getAbsolutePath());
            return completed;
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Failed to load state: " + e.getMessage());
            return new BitSet(metadata.getPieces().length / 20); // Return empty on error
        }
    }
}

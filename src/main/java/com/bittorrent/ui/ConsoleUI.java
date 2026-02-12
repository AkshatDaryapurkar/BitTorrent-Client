package com.bittorrent.ui;

import com.bittorrent.peer.ConnectionManager;
import com.bittorrent.piece.PieceManager;
import com.bittorrent.torrent.TorrentMetadata;

import java.util.BitSet;

public class ConsoleUI implements Runnable {
    private final PieceManager pieceManager;
    private final ConnectionManager connectionManager;
    private final TorrentMetadata metadata;
    private volatile boolean running = false;

    public ConsoleUI(PieceManager pieceManager, ConnectionManager connectionManager, TorrentMetadata metadata) {
        this.pieceManager = pieceManager;
        this.connectionManager = connectionManager;
        this.metadata = metadata;
    }

    public void start() {
        running = true;
        new Thread(this, "ConsoleUI-Thread").start();
    }

    public void stop() {
        running = false;
    }

    @Override
    public void run() {
        System.out.println("Starting Download: " + metadata.getName());
        long totalBytes = metadata.getTotalLength();

        while (running) {
            try {
                Thread.sleep(1000); // Update every second

                if (pieceManager == null)
                    continue;

                BitSet completed = pieceManager.getCompletedPieces();
                int piecesCount = metadata.getPieces().length / 20;
                int completedCount = completed.cardinality();

                double progress = (double) completedCount / piecesCount * 100.0;
                int peers = connectionManager.getActiveConnectionCount();

                // Construct progress bar
                int barWidth = 50;
                int filledWidth = (int) (progress / 100.0 * barWidth);
                StringBuilder bar = new StringBuilder("[");
                for (int i = 0; i < barWidth; i++) {
                    if (i < filledWidth)
                        bar.append("=");
                    else if (i == filledWidth)
                        bar.append(">");
                    else
                        bar.append(" ");
                }
                bar.append("]");

                // Print status (using carriage return \r to overwrite line)
                String status = String.format("\r%s %.2f%% Peers: %d [%d/%d Pieces]",
                        bar.toString(), progress, peers, completedCount, piecesCount);

                System.out.write(status.getBytes());

                if (completedCount == piecesCount) {
                    System.out.println("\nDownload Complete!");
                    // running = false; // Keep running to show seeding status? Or stop?
                    // For now, let's keep it running but maybe slow down updates
                }

            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        System.out.println("\nCLI Stopped.");
    }
}

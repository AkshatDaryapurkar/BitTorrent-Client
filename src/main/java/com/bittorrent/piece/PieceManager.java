package com.bittorrent.piece;

import com.bittorrent.peer.PeerConnection;
import com.bittorrent.peer.PeerMessage;
import com.bittorrent.torrent.TorrentMetadata;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class PieceManager {
    private final TorrentMetadata metadata;
    private final BitSet completedPieces; // Pieces we have
    private final Map<PeerConnection, BitSet> peerPieces; // Pieces peers have
    // Pieces currently being downloaded (Piece objects)
    private final Map<Integer, Piece> activePieces;

    private com.bittorrent.io.FileManager fileManager;

    private final int totalPieces;

    public PieceManager(TorrentMetadata metadata) {
        this.metadata = metadata;
        this.totalPieces = metadata.getPieces().length / 20;
        this.completedPieces = new BitSet(totalPieces);
        this.peerPieces = new ConcurrentHashMap<>();
        this.activePieces = new ConcurrentHashMap<>();
    }

    public void setFileManager(com.bittorrent.io.FileManager fileManager) {
        this.fileManager = fileManager;
    }

    public synchronized void addPeer(PeerConnection peer) {
        peerPieces.put(peer, new BitSet(totalPieces));
    }

    public synchronized void removePeer(PeerConnection peer) {
        peerPieces.remove(peer);
        // cleaning up assigned requests would happen here
    }

    public synchronized void handleBitfield(PeerConnection peer, byte[] bitfield) {
        BitSet peerSet = peerPieces.get(peer);
        if (peerSet == null)
            return;

        for (int i = 0; i < bitfield.length * 8; i++) {
            if (i >= totalPieces)
                break;
            if ((bitfield[i / 8] & (1 << (7 - (i % 8)))) != 0) {
                peerSet.set(i);
            }
        }
    }

    public synchronized void handleHave(PeerConnection peer, int pieceIndex) {
        BitSet peerSet = peerPieces.get(peer);
        if (peerSet != null && pieceIndex < totalPieces) {
            peerSet.set(pieceIndex);
        }
    }

    public synchronized boolean isInteresting(PeerConnection peer) {
        BitSet peerHas = peerPieces.get(peer);
        if (peerHas == null)
            return false;

        BitSet interesting = (BitSet) peerHas.clone();
        interesting.andNot(completedPieces);
        return !interesting.isEmpty();
    }

    public synchronized byte[] getBitfieldBytes() {
        int byteCount = (totalPieces + 7) / 8;
        byte[] bitfield = new byte[byteCount];
        for (int i = 0; i < totalPieces; i++) {
            if (completedPieces.get(i)) {
                bitfield[i / 8] |= (1 << (7 - (i % 8)));
            }
        }
        return bitfield;
    }

    public boolean isPieceComplete(int index) {
        return completedPieces.get(index);
    }

    public synchronized void markPieceComplete(int index) {
        completedPieces.set(index);
        activePieces.remove(index);
    }

    public synchronized PeerMessage getNextRequest(PeerConnection peer) {
        if (peer.isChoked())
            return null;

        BitSet peerHas = peerPieces.get(peer);
        if (peerHas == null || peerHas.isEmpty())
            return null;

        // 1. Identify interesting pieces (peer has, we don't)
        List<Integer> interesting = new ArrayList<>();
        for (int i = 0; i < totalPieces; i++) {
            if (peerHas.get(i) && !completedPieces.get(i)) {
                interesting.add(i);
            }
        }

        if (interesting.isEmpty())
            return null;

        // 2. Rarest-First Strategy
        // Count availability for each interesting piece
        Map<Integer, Integer> availability = new HashMap<>();
        for (int index : interesting) {
            int count = 0;
            for (BitSet set : peerPieces.values()) {
                if (set.get(index))
                    count++;
            }
            availability.put(index, count);
        }

        // Sort by rarity (ascending count)
        Collections.sort(interesting, Comparator.comparingInt(availability::get));

        // 3. Select Piece to request
        // For simplicity in Phase 5, pick the rarest one that isn't fully active or
        // needs blocks
        // We need a way to track "Active" pieces so we don't download same piece from
        // everyone redundantly immediately
        // For now, let's just pick the first rarest one.

        int selectedIndex = interesting.get(0);

        Piece piece = activePieces.get(selectedIndex);
        if (piece == null) {
            // Start new piece
            long length = metadata.getPieceLength();
            // Handle last piece length
            if (selectedIndex == totalPieces - 1) {
                long total = metadata.getTotalLength();
                long remainder = total % metadata.getPieceLength();
                if (remainder > 0)
                    length = remainder;
            }

            // Extract hash
            byte[] hash = new byte[20];
            System.arraycopy(metadata.getPieces(), selectedIndex * 20, hash, 0, 20);

            piece = new Piece(selectedIndex, length, hash);
            activePieces.put(selectedIndex, piece);
        }

        // Find a missing block
        for (int i = 0; i < piece.getTotalBlocks(); i++) {
            if (!piece.hasBlock(i)) {
                // Check if we already requested this block?
                // For Phase 5 basic implementation, we won't track outstanding requests per
                // block yet,
                // just return next missing one.
                int offset = i * piece.getBlockSize();
                int len = Math.min(piece.getBlockSize(), (int) piece.getLength() - offset);
                return PeerMessage.request(selectedIndex, offset, len);
            }
        }

        return null;
    }

    public synchronized Piece getActivePiece(int index) {
        return activePieces.get(index);
    }

    public synchronized BitSet getCompletedPieces() {
        return (BitSet) completedPieces.clone(); // Return a copy for safety
    }

    public synchronized void restoreState(BitSet loadedState) {
        this.completedPieces.clear();
        this.completedPieces.or(loadedState);
        // Recalculate or verify active pieces if needed?
        // For simple resume, just load the bitset.
        System.out.println("Restored state: " + completedPieces.cardinality() + " pieces complete.");
    }

    public synchronized void handlePiece(PeerConnection peer, int index, int begin, byte[] blockData) {
        Piece piece = activePieces.get(index);
        if (piece == null)
            return; // Should not happen if we requested it

        piece.addBlock(begin, blockData);

        if (piece.isComplete()) {
            if (piece.checkHash()) {
                System.out.println("Piece " + index + " verified and complete!");
                markPieceComplete(index);

                try {
                    if (fileManager != null) {
                        fileManager.writePiece(piece);
                    }
                } catch (Exception e) {
                    System.err.println("Failed to write piece " + index + ": " + e.getMessage());
                }

                // Broadcast HAVE
                // In real impl: peer.broadcastHave(index)

            } else {
                System.err.println("Piece " + index + " failed hash check. Discarding.");
                activePieces.remove(index); // Re-download
                // Disconnect peer?
            }
        }
    }
}

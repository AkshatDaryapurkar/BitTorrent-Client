package com.bittorrent.ui;

import com.bittorrent.peer.PeerConnection;
import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

public class PeerTableModel extends AbstractTableModel {
    private final String[] columnNames = { "IP Address", "Status", "Progress", "Down Speed", "Up Speed" };
    private List<PeerConnection> peers = new ArrayList<>();

    public void updatePeers(java.util.Collection<PeerConnection> activePeers) {
        this.peers = new ArrayList<>(activePeers);
        fireTableDataChanged();
    }

    @Override
    public int getRowCount() {
        return peers.size();
    }

    @Override
    public int getColumnCount() {
        return columnNames.length;
    }

    @Override
    public String getColumnName(int column) {
        return columnNames[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        if (rowIndex >= peers.size())
            return null;
        PeerConnection peer = peers.get(rowIndex);

        switch (columnIndex) {
            case 0:
                return peer.getAddress().getHostString() + ":" + peer.getAddress().getPort();
            case 1:
                return peer.getState().toString();
            case 2:
                // Note: PeerConnection currently doesn't track peer's bitfield in a way exposed
                // here
                // We'll show "Connected" or "Active"
                return peer.getState() == PeerConnection.State.CONNECTED ? "Active" : "-";
            case 3:
                return formatSpeed(peer.getDownloadSpeed());
            case 4:
                return formatSpeed(peer.getUploadSpeed());
            default:
                return null;
        }
    }

    private String formatSpeed(double bytesPerSec) {
        if (bytesPerSec < 1024)
            return String.format("%.1f B/s", bytesPerSec);
        if (bytesPerSec < 1024 * 1024)
            return String.format("%.1f KB/s", bytesPerSec / 1024);
        return String.format("%.2f MB/s", bytesPerSec / (1024 * 1024));
    }
}

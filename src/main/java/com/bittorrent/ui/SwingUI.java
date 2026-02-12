package com.bittorrent.ui;

import com.bittorrent.client.Client;
import com.bittorrent.peer.ConnectionManager;
import com.bittorrent.piece.PieceManager;
import com.bittorrent.torrent.TorrentMetadata;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.util.BitSet;

public class SwingUI extends JFrame {
    private final Client client;
    private PieceManager pieceManager;
    private ConnectionManager connectionManager;
    private TorrentMetadata metadata;

    // UI Components
    private JProgressBar progressBar;
    private JLabel nameLabel;
    private JLabel hashLabel;
    private JLabel statusLabel;
    private JLabel dlSpeedLabel;
    private JLabel ulSpeedLabel;
    private JLabel peersLabel;
    private JLabel pieceStatsLabel;
    private JLabel downloadedLabel;

    private PieceVisualizer pieceVisualizer;
    private PeerTableModel peerTableModel;
    private LogPanel logPanel;
    private Timer updateTimer;

    public SwingUI(Client client) {
        this.client = client;
        setupUI();
    }

    private void setupUI() {
        setTitle("BitTorrent Client");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(750, 550);
        setLocationRelativeTo(null);

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setBorder(new EmptyBorder(5, 5, 5, 5));

        tabbedPane.addTab("Overview", createOverviewPanel());
        tabbedPane.addTab("Peers", createPeersPanel());
        tabbedPane.addTab("Pieces", createPiecesPanel());

        logPanel = new LogPanel();
        tabbedPane.addTab("Logs", logPanel);

        add(tabbedPane, BorderLayout.CENTER);
        add(createControlPanel(), BorderLayout.SOUTH);

        // Update Timer (1000ms)
        updateTimer = new Timer(1000, e -> updateStats());
    }

    public void setDownloadInfo(PieceManager pm, ConnectionManager cm, TorrentMetadata md) {
        this.pieceManager = pm;
        this.connectionManager = cm;
        this.metadata = md;

        nameLabel.setText(md.getName());
        hashLabel.setText("Info Hash: " + md.getHexInfoHash());
        setTitle("BitTorrent - " + md.getName());
        log("Started download: " + md.getName());
    }

    private JPanel createOverviewPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(20, 20, 20, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.weightx = 1.0;

        // File Info
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        nameLabel = new JLabel("No Torrent Loaded");
        nameLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        panel.add(nameLabel, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(0, 5, 15, 5);
        hashLabel = new JLabel("Please select a .torrent file to begin.");
        hashLabel.setForeground(Color.GRAY);
        hashLabel.setFont(new Font("Monospaced", Font.PLAIN, 11));
        panel.add(hashLabel, gbc);

        // Progress
        gbc.gridy++;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(5, 5, 5, 5);
        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setPreferredSize(new Dimension(0, 25));
        panel.add(progressBar, gbc);

        // Stats Grid
        gbc.gridwidth = 1;
        gbc.gridy++;
        statusLabel = createStatLabel("Status:", "Idle");
        panel.add(statusLabel, gbc);

        gbc.gridx = 1;
        downloadedLabel = createStatLabel("Downloaded:", "0 MB / 0 MB");
        panel.add(downloadedLabel, gbc);

        gbc.gridx = 0;
        gbc.gridy++;
        dlSpeedLabel = createStatLabel("Down Speed:", "0 KB/s");
        panel.add(dlSpeedLabel, gbc);

        gbc.gridx = 1;
        ulSpeedLabel = createStatLabel("Up Speed:", "0 KB/s");
        panel.add(ulSpeedLabel, gbc);

        gbc.gridx = 0;
        gbc.gridy++;
        peersLabel = createStatLabel("Active Peers:", "0");
        panel.add(peersLabel, gbc);

        gbc.gridx = 1;
        pieceStatsLabel = createStatLabel("Pieces:", "0 / 0");
        panel.add(pieceStatsLabel, gbc);

        // Spacer
        gbc.gridx = 0;
        gbc.gridy++;
        gbc.gridwidth = 2;
        gbc.weighty = 1.0;
        panel.add(new JPanel(), gbc);

        return panel;
    }

    private JLabel createStatLabel(String prefix, String value) {
        JLabel label = new JLabel("<html><b>" + prefix + "</b> " + value + "</html>");
        label.setFont(new Font("SansSerif", Font.PLAIN, 13));
        return label;
    }

    private JPanel createPeersPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        peerTableModel = new PeerTableModel();
        JTable table = new JTable(peerTableModel);
        table.setFillsViewportHeight(true);
        table.setRowHeight(25);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private JPanel createPiecesPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        pieceVisualizer = new PieceVisualizer();
        JScrollPane scrollPane = new JScrollPane(pieceVisualizer);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Download Progress Grid"));

        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createControlPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        panel.setBorder(new EmptyBorder(5, 10, 5, 10));

        JButton openButton = new JButton("Open Torrent");
        openButton.addActionListener(e -> openTorrentFile());

        JButton stopButton = new JButton("Stop");
        stopButton.addActionListener(e -> {
            stop();
            log("User stopped download manually.");
        });

        panel.add(openButton);
        panel.add(stopButton);
        return panel;
    }

    private void openTorrentFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Torrent Files", "torrent"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            client.startDownload(file, new File("../downloads"));
        }
    }

    public void log(String message) {
        if (logPanel != null) {
            logPanel.log(message);
        }
    }

    public void start() {
        setVisible(true);
        updateTimer.start();
    }

    public void stop() {
        updateTimer.stop();
        statusLabel.setText("<html><b>Status:</b> Stopped</html>");
        log("Client stopped.");
    }

    private void updateStats() {
        if (pieceManager == null || connectionManager == null || metadata == null)
            return;

        // Update Backend stats
        connectionManager.updateAllSpeeds();

        BitSet completed = pieceManager.getCompletedPieces();
        int pieceCount = metadata.getPieces().length / 20;
        int completedCount = completed.cardinality();

        double progress = (float) completedCount / pieceCount * 100.0;
        long downloaded = (long) completedCount * metadata.getPieceLength();
        if (completedCount == pieceCount)
            downloaded = metadata.getTotalLength();

        // UI Updates
        progressBar.setValue((int) progress);
        progressBar.setString(String.format("%.2f%%", progress));

        statusLabel.setText(
                "<html><b>Status:</b> " + (completedCount == pieceCount ? "Seeding" : "Downloading") + "</html>");
        downloadedLabel.setText(String.format("<html><b>Downloaded:</b> %.2f MB / %.2f MB</html>",
                downloaded / (1024.0 * 1024.0), metadata.getTotalLength() / (1024.0 * 1024.0)));

        dlSpeedLabel
                .setText("<html><b>Down Speed:</b> " + formatSpeed(connectionManager.getDownloadSpeed()) + "</html>");
        ulSpeedLabel.setText("<html><b>Up Speed:</b> " + formatSpeed(connectionManager.getUploadSpeed()) + "</html>");
        peersLabel.setText("<html><b>Active Peers:</b> " + connectionManager.getActiveConnectionCount() + "</html>");
        pieceStatsLabel.setText(String.format("<html><b>Pieces:</b> %d / %d</html>", completedCount, pieceCount));

        pieceVisualizer.updateState(completed, pieceCount);
        peerTableModel.updatePeers(connectionManager.getConnections());
    }

    private String formatSpeed(double bytesPerSec) {
        if (bytesPerSec < 1024)
            return String.format("%.1f B/s", bytesPerSec);
        if (bytesPerSec < 1024 * 1024)
            return String.format("%.1f KB/s", bytesPerSec / 1024);
        return String.format("%.2f MB/s", bytesPerSec / (1024 * 1024));
    }
}

package com.bittorrent.ui;

import javax.swing.*;
import java.awt.*;
import java.util.BitSet;

public class PieceVisualizer extends JComponent {
    private BitSet completedPieces;
    private int pieceCount;
    private static final Color COLOR_EMPTY = new Color(240, 240, 240);
    private static final Color COLOR_COMPLETED = new Color(76, 175, 80); // Material Green
    private static final Color COLOR_BORDER = new Color(200, 200, 200);

    public PieceVisualizer() {
        setPreferredSize(new Dimension(400, 150));
    }

    public void updateState(BitSet completedPieces, int pieceCount) {
        this.completedPieces = completedPieces;
        this.pieceCount = pieceCount;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (pieceCount <= 0)
            return;

        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();

        // Calculate grid
        int boxSize = 12;
        int padding = 2;

        if (pieceCount > 5000) {
            boxSize = 4;
            padding = 1;
        } else if (pieceCount > 1000) {
            boxSize = 8;
            padding = 1;
        }

        int cols = Math.max(1, w / (boxSize + padding));
        int rows = (pieceCount + cols - 1) / cols;

        for (int i = 0; i < pieceCount; i++) {
            int r = i / cols;
            int c = i % cols;

            int x = c * (boxSize + padding);
            int y = r * (boxSize + padding);

            if (completedPieces != null && completedPieces.get(i)) {
                g2.setColor(COLOR_COMPLETED);
            } else {
                g2.setColor(COLOR_EMPTY);
            }

            g2.fillRect(x, y, boxSize, boxSize);
            g2.setColor(COLOR_BORDER);
            g2.drawRect(x, y, boxSize, boxSize);
        }

        // Update preferred size if rows changed significantly (auto-scroll support)
        int preferredHeight = rows * (boxSize + padding);
        if (Math.abs(getPreferredSize().height - preferredHeight) > 20) {
            setPreferredSize(new Dimension(w, preferredHeight));
            revalidate();
        }
    }
}

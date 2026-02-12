package com.bittorrent.ui;

import javax.swing.*;
import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class LogPanel extends JPanel {
    private final JTextArea textArea;
    private final SimpleDateFormat df = new SimpleDateFormat("HH:mm:ss");

    public LogPanel() {
        setLayout(new BorderLayout());
        textArea = new JTextArea();
        textArea.setEditable(false);
        textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        textArea.setBackground(new Color(245, 245, 245));

        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        add(scrollPane, BorderLayout.CENTER);
    }

    public void log(String message) {
        String timestamp = df.format(new Date());
        textArea.append("[" + timestamp + "] " + message + "\n");
        // Auto-scroll to bottom
        textArea.setCaretPosition(textArea.getDocument().getLength());
    }
}

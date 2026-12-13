package org.example.view;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class RoomDialog extends JDialog {

    public interface RoomDialogListener {
        void onCreateRoom(String roomId);
        void onJoinRoom(String roomId);
    }

    private static final Color BG = Color.WHITE;
    private static final Color TEXT_MUTED = new Color(110, 118, 129);
    private static final Color ACCENT_CREATE = new Color(38, 166, 91);
    private static final Color ACCENT_JOIN = new Color(52, 120, 220);
    private static final Color ACCENT_CANCEL = new Color(210, 213, 218);
    private static final Font FONT_LABEL = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font FONT_FIELD = new Font("Segoe UI", Font.PLAIN, 14);
    private static final Font FONT_BUTTON = new Font("Segoe UI", Font.BOLD, 12);

    private final JTextField roomField;

    public RoomDialog(JFrame owner, RoomDialogListener listener) {
        super(owner, "Room", true);
        setResizable(false);
        setSize(360, 210);
        setLocationRelativeTo(owner);

        JPanel content = new JPanel();
        content.setBackground(BG);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(new EmptyBorder(22, 26, 22, 26));

        JLabel label = new JLabel("Room name");
        label.setFont(FONT_LABEL);
        label.setForeground(TEXT_MUTED);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        this.roomField = new JTextField();
        roomField.setFont(FONT_FIELD);
        roomField.setAlignmentX(Component.LEFT_ALIGNMENT);
        roomField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        roomField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(200, 204, 209), 1, true),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));

        JPanel buttonRow = new JPanel(new GridLayout(1, 3, 10, 0));
        buttonRow.setOpaque(false);
        buttonRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        buttonRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));

        JButton btnCreate = flatButton("Create", ACCENT_CREATE, Color.WHITE);
        JButton btnJoin = flatButton("Join", ACCENT_JOIN, Color.WHITE);
        JButton btnCancel = flatButton("Cancel", ACCENT_CANCEL, new Color(60, 60, 60));

        buttonRow.add(btnCreate);
        buttonRow.add(btnJoin);
        buttonRow.add(btnCancel);

        content.add(label);
        content.add(Box.createVerticalStrut(6));
        content.add(roomField);
        content.add(Box.createVerticalStrut(22));
        content.add(buttonRow);

        btnCreate.addActionListener(e -> {
            String roomId = roomField.getText().trim();
            if (roomId.isEmpty()) {
                roomField.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(214, 69, 69), 1, true),
                        BorderFactory.createEmptyBorder(4, 8, 4, 8)
                ));
                roomField.requestFocusInWindow();
                return;
            }
            listener.onCreateRoom(roomId);
        });

        btnJoin.addActionListener(e -> {
            String roomId = roomField.getText().trim();
            if (roomId.isEmpty()) {
                roomField.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(214, 69, 69), 1, true),
                        BorderFactory.createEmptyBorder(4, 8, 4, 8)
                ));
                roomField.requestFocusInWindow();
                return;
            }
            listener.onJoinRoom(roomId);
        });

        btnCancel.addActionListener(e -> dispose());

        setContentPane(content);
    }

    private JButton flatButton(String text, Color background, Color foreground) {
        JButton button = new JButton(text);
        button.setFont(FONT_BUTTON);
        button.setForeground(foreground);
        button.setBackground(background);
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    public void close() {
        SwingUtilities.invokeLater(this::dispose);
    }

    public void showError(String message) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(
                    this,
                    message,
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
            roomField.setText("");
            roomField.requestFocusInWindow();
        });
    }

    public void showCreatedSuccess(String roomId) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(
                    this,
                    "Room '" + roomId + "' created successfully!\nWaiting for an opponent to join...",
                    "Room Created",
                    JOptionPane.INFORMATION_MESSAGE
            );
        });
    }
}
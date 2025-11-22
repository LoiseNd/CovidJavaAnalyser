package app.ui;

import app.db.DBConnection;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;

public class LoginFrame extends JFrame {
    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JButton btnLogin;
    private JLabel lblStatus;

    public LoginFrame() {
        setTitle("COVID Data Analyser - Login");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(400, 250);
        setLocationRelativeTo(null);
        setLayout(new GridBagLayout());

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel lblTitle = new JLabel("Welcome,Login", SwingConstants.CENTER);
        lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 18));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        add(lblTitle, gbc);

        gbc.gridwidth = 1;
        gbc.gridx = 0;
        gbc.gridy = 1;
        add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        txtUsername = new JTextField(15);
        add(txtUsername, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        txtPassword = new JPasswordField(15);
        add(txtPassword, gbc);

        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        btnLogin = new JButton("Login");
        add(btnLogin, gbc);

        gbc.gridy++;
        JButton btnRegister = new JButton("Register");
        add(btnRegister, gbc);

        // ✅ FIX: Place lblStatus AFTER the buttons, with correct layout position
        gbc.gridy++;
        lblStatus = new JLabel("", SwingConstants.CENTER);
        lblStatus.setForeground(Color.RED);
        add(lblStatus, gbc);

        // --- Events ---
        btnLogin.addActionListener(e -> authenticate());
        btnRegister.addActionListener(e -> {
            new RegisterFrame().setVisible(true);
        });

        // Optional: Press Enter to trigger login
        getRootPane().setDefaultButton(btnLogin);
    }

    private void authenticate() {
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            lblStatus.setText("Enter both username and password.");
            lblStatus.repaint(); // ensure it's visible
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            String sql = "SELECT * FROM users WHERE username=? AND password=?";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, username);
            ps.setString(2, password);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                String fullName = rs.getString("full_name");
                JOptionPane.showMessageDialog(this,
                        "Welcome, " + fullName + "!",
                        "Login Successful", JOptionPane.INFORMATION_MESSAGE);
                dispose(); // close login window
                SwingUtilities.invokeLater(() -> new DashboardDemo().setVisible(true));
            } else {
                lblStatus.setText("Invalid credentials. Try again.");
                lblStatus.repaint(); // 🔧 ensures label updates immediately
                txtPassword.setText(""); // optional clear
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            lblStatus.setText("Database error. Check connection.");
            lblStatus.repaint();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}

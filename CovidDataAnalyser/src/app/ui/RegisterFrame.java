package app.ui;

import app.db.DBConnection;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;

public class RegisterFrame extends JFrame {
    private JTextField txtFullName, txtUsername;
    private JPasswordField txtPassword;
    private JButton btnRegister, btnCancel;
    private JLabel lblStatus;

    public RegisterFrame() {
        setTitle("Register New User");
        setSize(400, 300);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new GridBagLayout());

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel lblTitle = new JLabel("Create New Account", SwingConstants.CENTER);
        lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 18));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        add(lblTitle, gbc);

        gbc.gridwidth = 1;
        gbc.gridy++;
        gbc.gridx = 0; add(new JLabel("Full Name:"), gbc);
        gbc.gridx = 1; txtFullName = new JTextField(15); add(txtFullName, gbc);

        gbc.gridy++;
        gbc.gridx = 0; add(new JLabel("Username:"), gbc);
        gbc.gridx = 1; txtUsername = new JTextField(15); add(txtUsername, gbc);

        gbc.gridy++;
        gbc.gridx = 0; add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; txtPassword = new JPasswordField(15); add(txtPassword, gbc);

        gbc.gridy++;
        gbc.gridx = 0; gbc.gridwidth = 2;
        btnRegister = new JButton("Register");
        add(btnRegister, gbc);

        gbc.gridy++;
        btnCancel = new JButton("Cancel");
        add(btnCancel, gbc);

        gbc.gridy++;
        lblStatus = new JLabel("", SwingConstants.CENTER);
        lblStatus.setForeground(Color.RED);
        add(lblStatus, gbc);

        // Actions
        btnRegister.addActionListener(e -> registerUser());
        btnCancel.addActionListener(e -> dispose());
    }

    private void registerUser() {
        String fullName = txtFullName.getText().trim();
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

        if (fullName.isEmpty() || username.isEmpty() || password.isEmpty()) {
            lblStatus.setText("Please fill in all fields.");
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            String sql = "INSERT INTO users (full_name, username, password) VALUES (?, ?, ?)";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, fullName);
            ps.setString(2, username);
            ps.setString(3, password);

            ps.executeUpdate();
            JOptionPane.showMessageDialog(this,
                    "User registered successfully!",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            dispose(); // close the register window
        } catch (SQLIntegrityConstraintViolationException ex) {
            lblStatus.setText("Username already exists!");
        } catch (SQLException ex) {
            ex.printStackTrace();
            lblStatus.setText("Database error.");
        }
    }
}

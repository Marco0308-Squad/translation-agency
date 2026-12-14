package com.agency.dao;

import com.agency.db.DB;
import com.agency.model.Client;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ClientDao {
    private Client map(ResultSet rs) throws SQLException {
        Client c = new Client();
        c.id = rs.getInt("id");
        c.name = rs.getString("name");
        c.company = rs.getString("company");
        c.email = rs.getString("email");
        c.phone = rs.getString("phone");
        Timestamp ts = rs.getTimestamp("created_at");
        c.createdAt = ts == null ? null : ts.toString().replace(".0", "");
        c.jobCount = rs.getInt("job_count");
        c.totalAmount = rs.getDouble("total_amount");
        return c;
    }

    public List<Client> findAll() throws SQLException {
        String sql = "SELECT c.*, COUNT(j.id) AS job_count, COALESCE(SUM(j.amount),0) AS total_amount " +
                "FROM clients c LEFT JOIN jobs j ON j.client_id = c.id GROUP BY c.id ORDER BY c.id DESC";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            List<Client> out = new ArrayList<>(); while (rs.next()) out.add(map(rs)); return out;
        }
    }

    public Client findById(int id) throws SQLException {
        String sql = "SELECT c.*, COUNT(j.id) AS job_count, COALESCE(SUM(j.amount),0) AS total_amount " +
                "FROM clients c LEFT JOIN jobs j ON j.client_id = c.id WHERE c.id=? GROUP BY c.id";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public Client insert(Client in) throws SQLException {
        String sql = "INSERT INTO clients (name, company, email, phone) VALUES (?,?,?,?)";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, in.name); ps.setString(2, in.company); ps.setString(3, in.email); ps.setString(4, in.phone);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) { if (keys.next()) return findById(keys.getInt(1)); }
        }
        return null;
    }

    public boolean delete(int id) throws SQLException {
        try (Connection con = DB.get()) {
            try (PreparedStatement chk = con.prepareStatement("SELECT COUNT(*) FROM jobs WHERE client_id=?")) {
                chk.setInt(1, id); try (ResultSet rs = chk.executeQuery()) { rs.next(); if (rs.getInt(1) > 0) throw new SQLException("Cannot delete client with existing jobs"); }
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM clients WHERE id=?")) { ps.setInt(1, id); return ps.executeUpdate() > 0; }
        }
    }
}

package com.agency.dao;

import com.agency.db.DB;
import com.agency.model.Translator;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TranslatorDao {
    private Translator map(ResultSet rs) throws SQLException {
        Translator t = new Translator();
        t.id = rs.getInt("id");
        t.name = rs.getString("name");
        t.email = rs.getString("email");
        t.phone = rs.getString("phone");
        t.languages = rs.getString("languages");
        t.ratePerWord = rs.getDouble("rate_per_word");
        Timestamp ts = rs.getTimestamp("created_at");
        t.createdAt = ts == null ? null : ts.toString().replace(".0", "");
        t.jobCount = rs.getInt("job_count");
        return t;
    }

    public List<Translator> findAll() throws SQLException {
        String sql = "SELECT t.*, COUNT(j.id) AS job_count FROM translators t LEFT JOIN jobs j ON j.translator_id=t.id GROUP BY t.id ORDER BY t.id DESC";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            List<Translator> out = new ArrayList<>(); while (rs.next()) out.add(map(rs)); return out;
        }
    }

    public Translator findById(int id) throws SQLException {
        String sql = "SELECT t.*, COUNT(j.id) AS job_count FROM translators t LEFT JOIN jobs j ON j.translator_id=t.id WHERE t.id=? GROUP BY t.id";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id); try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public Translator insert(Translator in) throws SQLException {
        String sql = "INSERT INTO translators (name,email,phone,languages,rate_per_word) VALUES (?,?,?,?,?)";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, in.name); ps.setString(2, in.email); ps.setString(3, in.phone); ps.setString(4, in.languages); ps.setDouble(5, in.ratePerWord);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) { if (keys.next()) return findById(keys.getInt(1)); }
        }
        return null;
    }

    public boolean delete(int id) throws SQLException {
        try (Connection con = DB.get()) {
            try (PreparedStatement chk = con.prepareStatement("SELECT COUNT(*) FROM jobs WHERE translator_id=?")) {
                chk.setInt(1, id); try (ResultSet rs = chk.executeQuery()) { rs.next(); if (rs.getInt(1) > 0) throw new SQLException("Cannot delete translator assigned to jobs"); }
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM translators WHERE id=?")) { ps.setInt(1, id); return ps.executeUpdate() > 0; }
        }
    }
}

package com.agency.dao;

import com.agency.db.DB;
import com.agency.model.Job;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class JobDao {

    private static final String SELECT =
        "SELECT j.*, c.name AS client_name, c.company AS client_company, " +
        "t.name AS translator_name, t.languages AS translator_languages " +
        "FROM jobs j " +
        "JOIN clients c ON c.id = j.client_id " +
        "LEFT JOIN translators t ON t.id = j.translator_id ";

    private Job map(ResultSet rs) throws SQLException {
        Job j = new Job();
        j.id = rs.getInt("id");
        j.clientId = rs.getInt("client_id");
        int tid = rs.getInt("translator_id");
        j.translatorId = rs.wasNull() ? null : tid;
        j.title = rs.getString("title");
        j.sourceLang = rs.getString("source_lang");
        j.targetLang = rs.getString("target_lang");
        j.wordCount = rs.getInt("word_count");
        j.ratePerWord = rs.getDouble("rate_per_word");
        j.amount = rs.getDouble("amount");
        j.status = rs.getString("status");
        Date d = rs.getDate("due_date");
        j.dueDate = d == null ? null : d.toString();
        j.notes = rs.getString("notes");
        Timestamp ts = rs.getTimestamp("created_at");
        j.createdAt = ts == null ? null : ts.toString().replace(".0", "");
        j.clientName = rs.getString("client_name");
        j.clientCompany = rs.getString("client_company");
        j.translatorName = rs.getString("translator_name");
        j.translatorLanguages = rs.getString("translator_languages");
        return j;
    }

    public List<Job> findAll(String status) throws SQLException {
        String sql = SELECT;
        boolean hasStatus = status != null && !status.isBlank();
        if (hasStatus) sql += "WHERE j.status = ? ";
        sql += "ORDER BY j.id DESC";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql)) {
            if (hasStatus) ps.setString(1, status);
            try (ResultSet rs = ps.executeQuery()) {
                List<Job> out = new ArrayList<>(); while (rs.next()) out.add(map(rs)); return out;
            }
        }
    }

    public Job findById(int id) throws SQLException {
        String sql = SELECT + "WHERE j.id = ?";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id); try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public Job insert(Job j) throws SQLException {
        String sql = "INSERT INTO jobs (client_id,translator_id,title,source_lang,target_lang,word_count,rate_per_word,amount,status,due_date,notes) VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, j);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) { if (keys.next()) return findById(keys.getInt(1)); }
        }
        return null;
    }

    public Job update(int id, Job j) throws SQLException {
        String sql = "UPDATE jobs SET client_id=?,translator_id=?,title=?,source_lang=?,target_lang=?,word_count=?,rate_per_word=?,amount=?,status=?,due_date=?,notes=? WHERE id=?";
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement(sql)) {
            bind(ps, j);
            ps.setInt(12, id);
            if (ps.executeUpdate() == 0) return null;
            return findById(id);
        }
    }

    private void bind(PreparedStatement ps, Job j) throws SQLException {
        ps.setInt(1, j.clientId);
        if (j.translatorId == null) ps.setNull(2, Types.INTEGER); else ps.setInt(2, j.translatorId);
        ps.setString(3, j.title);
        ps.setString(4, j.sourceLang);
        ps.setString(5, j.targetLang);
        ps.setInt(6, j.wordCount);
        ps.setDouble(7, j.ratePerWord);
        ps.setDouble(8, j.amount);
        ps.setString(9, j.status);
        if (j.dueDate == null || j.dueDate.isBlank()) ps.setNull(10, Types.DATE); else ps.setDate(10, Date.valueOf(j.dueDate));
        ps.setString(11, j.notes);
    }

    public boolean updateStatus(int id, String status) throws SQLException {
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement("UPDATE jobs SET status=? WHERE id=?")) {
            ps.setString(1, status); ps.setInt(2, id); return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int id) throws SQLException {
        try (Connection con = DB.get(); PreparedStatement ps = con.prepareStatement("DELETE FROM jobs WHERE id=?")) {
            ps.setInt(1, id); return ps.executeUpdate() > 0;
        }
    }

    public Map<String, Object> stats() throws SQLException {
        String sql = "SELECT COUNT(*) total, " +
                "SUM(CASE WHEN status='PENDING' THEN 1 ELSE 0 END) pending, " +
                "SUM(CASE WHEN status='IN_PROGRESS' THEN 1 ELSE 0 END) in_progress, " +
                "SUM(CASE WHEN status='COMPLETED' THEN 1 ELSE 0 END) completed, " +
                "SUM(CASE WHEN status='DELIVERED' THEN 1 ELSE 0 END) delivered, " +
                "COALESCE(SUM(amount),0) total_value, " +
                "COALESCE(SUM(CASE WHEN status IN ('COMPLETED','DELIVERED') THEN amount ELSE 0 END),0) earned_value " +
                "FROM jobs";
        try (Connection con = DB.get(); Statement st = con.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("total", rs.getInt("total"));
            m.put("pending", rs.getInt("pending"));
            m.put("inProgress", rs.getInt("in_progress"));
            m.put("completed", rs.getInt("completed"));
            m.put("delivered", rs.getInt("delivered"));
            m.put("totalValue", rs.getDouble("total_value"));
            m.put("earnedValue", rs.getDouble("earned_value"));
            try (Statement st2 = con.createStatement()) {
                try (ResultSet r2 = st2.executeQuery("SELECT COUNT(*) FROM clients")) { r2.next(); m.put("clients", r2.getInt(1)); }
                try (ResultSet r3 = st2.executeQuery("SELECT COUNT(*) FROM translators")) { r3.next(); m.put("translators", r3.getInt(1)); }
            }
            return m;
        }
    }
}

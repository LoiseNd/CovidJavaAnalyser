package app.db;

import java.sql.*;
import java.util.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Date;


/**
 * Handles SQL queries and data retrieval from the covid_analysis database.
 */
public class CovidDAO {

    /**
     * Gets list of all region names.
     */
    public List<String> getAllRegions() throws SQLException {
        String sql = "SELECT region_name FROM regions ORDER BY region_name";
        List<String> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(rs.getString("region_name"));
        }
        return list;
    }
    //gets stats for the the stacked chart
    /**
     * Gets total new cases and recoveries per date across ALL regions.
     */
    public List<DailyStats> getAllRegionDailyTotals() throws SQLException {
        String sql = """
        SELECT date, 
               SUM(new_cases) AS total_cases, 
               SUM(recoveries) AS total_recoveries, 
               SUM(deaths) AS total_deaths
        FROM daily_reports
        WHERE date <> '0000-00-00'
        GROUP BY date
        ORDER BY date
    """;

        List<DailyStats> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                list.add(new DailyStats(
                        rs.getDate("date"),
                        rs.getInt("total_cases"),
                        rs.getInt("total_recoveries"),
                        rs.getInt("total_deaths")
                ));
            }
        }
        return list;
    }


    /**
     * Gets daily new case counts for a given region.
     */
    public List<Object[]> getDailyForRegion(String region) throws SQLException {
        String sql = "SELECT d.date, d.new_cases " +
                "FROM daily_reports d " +
                "JOIN regions r ON d.region_id = r.region_id " +
                "WHERE r.region_name = ? ORDER BY d.date";
        List<Object[]> rows = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, region);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date date = rs.getDate("date");
                    int cases = rs.getInt("new_cases");
                    rows.add(new Object[]{date, cases});
                }
            }
        }
        return rows;
    }

    /**
     * Gets 7-day moving average of new cases for each date in a region.
     * Works in MySQL 8+.
     */
    /**
     * Calculates Case Fatality Rate (deaths / new_cases * 100) per date for a given region.
     */
    public List<Object[]> getFatalityRate(String region) throws SQLException {
        String sql = """
        SELECT d.date,
               CASE 
                    WHEN SUM(d.new_cases) = 0 THEN 0
                    ELSE ROUND((SUM(d.deaths) / SUM(d.new_cases)) * 100, 2)
               END AS fatality_rate
        FROM daily_reports d
        JOIN regions r ON d.region_id = r.region_id
        WHERE r.region_name = ?
        GROUP BY d.date
        ORDER BY d.date
        """;

        List<Object[]> rows = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, region);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date date = rs.getDate("date");
                    double rate = rs.getDouble("fatality_rate");
                    rows.add(new Object[]{date, rate});
                }
            }
        }
        return rows;
    }
    public Object[] getPeakCaseDay(String region) throws SQLException {
        String sql = """
        SELECT date, new_cases 
        FROM daily_reports d
        JOIN regions r ON d.region_id = r.region_id
        WHERE r.region_name = ?
        ORDER BY new_cases DESC
        LIMIT 1
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, region);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Object[]{ rs.getDate("date"), rs.getInt("new_cases") };
                }
            }
        }
        return null;
    }
    public List<Object[]> getRegionComparison() throws SQLException {
        String sql = """
        SELECT r.region_name, SUM(d.new_cases) AS total_cases
        FROM daily_reports d
        JOIN regions r ON d.region_id = r.region_id
        GROUP BY r.region_name
        ORDER BY total_cases DESC
        """;

        List<Object[]> rows = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                rows.add(new Object[]{
                        rs.getString("region_name"),
                        rs.getInt("total_cases")
                });
            }
        }
        return rows;
    }
    public static class DailyStats {
        public Date date;
        public int newCases;
        public int recoveries;
        public int deaths;
        public DailyStats(Date date, int newCases, int recoveries, int deaths) {
            this.date = date;
            this.newCases = newCases;
            this.recoveries = recoveries;
            this.deaths = deaths;
        }
    }

    public List<DailyStats> getDailyStats(int regionId) throws SQLException {
        String sql = "SELECT date, new_cases, recoveries, deaths FROM daily_reports " +
                "WHERE region_id = ? ORDER BY date";
        List<DailyStats> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, regionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new DailyStats(
                            rs.getDate("date"),
                            rs.getInt("new_cases"),
                            rs.getInt("recoveries"),
                            rs.getInt("deaths")
                    ));
                }
            }
        }
        return list;
    }
    public List<Double> computeMovingAverage(List<DailyStats> list) {
        List<Double> ma = new ArrayList<>(list.size());
        double sum = 0.0;
        Queue<Integer> window = new LinkedList<>();
        for (DailyStats d : list) {
            // add current day
            window.add(d.newCases);
            sum += d.newCases;
            // remove older than 7
            if (window.size() > 7) {
                Integer removed = window.remove();
                if (removed != null) sum -= removed;
            }
            double avg = window.isEmpty() ? 0.0 : (sum / (double) window.size());
            ma.add(avg);
        }
        return ma;
    }
    public List<Double> computeCfr(List<DailyStats> list) {
        List<Double> cfrList = new ArrayList<>(list.size());
        long totalCases = 0;
        long totalDeaths = 0;
        for (DailyStats d : list) {
            totalCases += d.newCases;
            totalDeaths += d.deaths;
            double cfr = (totalCases == 0) ? 0.0 : ((double) totalDeaths * 100.0 / (double) totalCases);
            cfrList.add(cfr);
        }
        return cfrList;
    }
    public DailyStats getPeakDay(List<DailyStats> list) {
        return list.stream()
                .max(Comparator.comparingInt(ds -> ds.newCases))
                .orElse(null);
    }



}

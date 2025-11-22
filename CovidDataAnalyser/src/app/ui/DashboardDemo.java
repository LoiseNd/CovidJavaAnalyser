package app.ui;

import app.db.CovidDAO;
import org.jfree.chart.*;
import org.jfree.data.time.Day;
import org.jfree.data.time.TimeSeries;
import org.jfree.data.time.TimeSeriesCollection;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import javax.swing.table.DefaultTableModel;
import java.sql.Date;

/**
 * Swing GUI that shows region selector, data table, and chart visualization.
 */
public class DashboardDemo extends JFrame {
    private JComboBox<String> cbRegion;
    private JTable tblData;
    private JPanel pnlChart;
    private CovidDAO dao = new CovidDAO();
    private JFreeChart currentChart;

    public DashboardDemo() {
        super("COVID-19 Dashboard");
        setLayout(new BorderLayout());

        // --- Top Panel ---
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        cbRegion = new JComboBox<>();
        cbRegion.addActionListener(e -> loadForSelected());
        JButton btnLoad = new JButton("Load Data");
        JButton btnExport = new JButton("Export Chart PNG");
        JButton btnShowFatality = new JButton("Show CFR (per day)");
        JButton btnRegionCompare = new JButton("Show Region Comparison");

        JButton btnShowStackedChart = new JButton("Show Stacked Chart");

         // default region id for testing
        // Simple panel for controls
        top.add(new JLabel("Region:"));
        top.add(cbRegion);
        top.add(btnLoad);
        top.add(btnExport);
        top.add(btnShowFatality);
        top.add(btnRegionCompare);
        //top.add(new JLabel("Region ID:"));
        //top.add(txtRegionId);
        //top.add(btnShowLineChart);
        top.add(btnShowStackedChart);


        add(top, BorderLayout.NORTH);
        // --- Split Pane for Table + Chart ---
        tblData = new JTable();
        pnlChart = new JPanel(new BorderLayout());
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(tblData), pnlChart);
        split.setDividerLocation(300);
        add(split, BorderLayout.CENTER);

        // --- Button Events ---
        btnLoad.addActionListener(e -> loadForSelected());
        btnExport.addActionListener(e -> exportChart());
        //btnShowLineChart.addActionListener(e -> {
            //int regionId = Integer.parseInt(txtRegionId.getText());
            //showCasesAndMovingAverage(regionId);
        //});
        btnShowStackedChart.addActionListener(e -> {
            showStackedCasesVsRecoveries(0); // regionId parameter is unused inside
        });


        btnShowFatality.addActionListener(e -> {
            String region = (String) cbRegion.getSelectedItem();
            if (region != null) showFatalityRateChart(region);
        });

        btnRegionCompare.addActionListener(e -> showRegionComparison());

        // --- Window setup ---
        setSize(1000, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        loadRegions(); // populate dropdown
    }

//private methods for functionalities
    private void loadRegions() {
        try {
            List<String> regs = dao.getAllRegions();
            cbRegion.removeAllItems();
            for (String r : regs) cbRegion.addItem(r);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error loading regions: " + e.getMessage());
        }
    }

    private void loadForSelected() {
        String region = (String) cbRegion.getSelectedItem();
        if (region == null) return;
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            List<Object[]> rows;
            @Override
            protected Void doInBackground() throws Exception {
                rows = dao.getDailyForRegion(region);
                return null;
            }
            @Override
            protected void done() {
                try {
                    get();
                    populateTable(rows);
                    showChart(rows, region);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(DashboardDemo.this, ex.getMessage());
                }
            }
        };
        worker.execute();
    }

    private void populateTable(List<Object[]> rows) {
        DefaultTableModel model = new DefaultTableModel(new String[]{"Date", "New Cases"}, 0);
        for (Object[] r : rows) model.addRow(new Object[]{r[0].toString(), r[1]});
        tblData.setModel(model);
    }

    private void showChart(List<Object[]> rows, String region) {
        TimeSeries series = new TimeSeries("New Cases");
        for (Object[] r : rows) {
            Date d = (Date) r[0];
            LocalDate ld = d.toLocalDate();
            Number val = (Number) r[1];
            series.addOrUpdate(new Day(ld.getDayOfMonth(), ld.getMonthValue(), ld.getYear()), val.doubleValue());

        }

        TimeSeriesCollection dataset = new TimeSeriesCollection(series);
        JFreeChart chart = ChartFactory.createTimeSeriesChart(
                "Daily COVID-19 Cases — " + region,
                "Date",
                "Cases",
                dataset,
                true,
                true,
                false
        );

        currentChart = chart;
        ChartPanel cp = new ChartPanel(chart);
        pnlChart.removeAll();
        pnlChart.add(cp, BorderLayout.CENTER);
        pnlChart.revalidate();
        try {
            Object[] peak = dao.getPeakCaseDay(region);
            if (peak != null) {
                Date peakDate = (Date) peak[0];
                int peakCases = (int) peak[1];
                JOptionPane.showMessageDialog(this,
                        "Peak Day for " + region + ": " + peakDate + "\nCases: " + peakCases,
                        "Peak Case Info", JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }

    }

    private void showFatalityRateChart(String region) {
        try {
            CovidDAO dao = new CovidDAO();
            List<Object[]> rows = dao.getFatalityRate(region); // each Object[] = { Date, double fatality_rate }

            if (rows == null || rows.isEmpty()) {
                JOptionPane.showMessageDialog(this, "No fatality-rate data for region: " + region);
                return;
            }

            // Convert rows into TimeSeries (date -> value)
            TimeSeries ts = new TimeSeries("Fatality Rate (%)");
            for (Object[] r : rows) {
                java.sql.Date d = (java.sql.Date) r[0];
                double val = ((Number) r[1]).doubleValue();
                java.time.LocalDate ld = d.toLocalDate();
                Day day = new Day(ld.getDayOfMonth(), ld.getMonthValue(), ld.getYear());
                ts.addOrUpdate(day, val);
            }

            TimeSeriesCollection dataset = new TimeSeriesCollection();
            dataset.addSeries(ts);

            JFreeChart chart = ChartFactory.createTimeSeriesChart(
                    "Fatality Rate (per day) — " + region,
                    "Date",
                    "Fatality Rate (%)",
                    dataset,
                    true, true, false
            );

            ChartPanel chartPanel = new ChartPanel(chart);
            chartPanel.setPreferredSize(new Dimension(900, 450));
            JFrame frame = new JFrame("Fatality Rate: " + region);
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.add(chartPanel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading fatality rate: " + ex.getMessage());
        }
    }


    private void exportChart() {
        try {
            if (currentChart == null) {
                JOptionPane.showMessageDialog(this, "Load a chart first!");
                return;
            }
            java.io.File out = new java.io.File("chart_" + System.currentTimeMillis() + ".png");
            org.jfree.chart.ChartUtilities.saveChartAsPNG(out, currentChart, 1000, 600);
            JOptionPane.showMessageDialog(this, "Chart saved: " + out.getAbsolutePath());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }
    private void showRegionComparison() {
        try {
            List<Object[]> rows = dao.getRegionComparison();
            DefaultCategoryDataset dataset = new DefaultCategoryDataset();

            for (Object[] r : rows) {
                dataset.addValue((Number) r[1], "Total Cases", (String) r[0]);
            }

            JFreeChart chart = ChartFactory.createBarChart(
                    "Total Cases by Region",
                    "Region",
                    "Total Cases",
                    dataset,
                    PlotOrientation.VERTICAL,
                    true, true, false
            );

            ChartPanel panel = new ChartPanel(chart);
            JFrame frame = new JFrame("Region Comparison");
            frame.add(panel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage());
        }
    }

    private void showCasesAndMovingAverage(int regionId) {
        try {
            CovidDAO dao = new CovidDAO();
            List<CovidDAO.DailyStats> stats = dao.getDailyStats(regionId);
            List<Double> ma = dao.computeMovingAverage(stats);

            TimeSeries seriesCases = new TimeSeries("New Cases");
            TimeSeries seriesMA = new TimeSeries("7-Day Moving Average");

            for (int i = 0; i < stats.size(); i++) {
                CovidDAO.DailyStats d = stats.get(i);
                LocalDate ld = d.date.toLocalDate();
                Day day = new Day(ld.getDayOfMonth(), ld.getMonthValue(), ld.getYear());
                seriesCases.add(day, d.newCases);
                seriesMA.add(day, ma.get(i));
            }

            TimeSeriesCollection dataset = new TimeSeriesCollection();
            dataset.addSeries(seriesCases);
            dataset.addSeries(seriesMA);

            JFreeChart chart = ChartFactory.createTimeSeriesChart(
                    "Cases & 7-Day Moving Average",
                    "Date",
                    "New Cases",
                    dataset,
                    true, true, false
            );

            ChartPanel chartPanel = new ChartPanel(chart);
            chartPanel.setPreferredSize(new Dimension(800, 400));
            JFrame frame = new JFrame("Cases Trend");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.add(chartPanel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Error loading chart: " + e.getMessage());
        }
    }
    private void showRegionComparisonChart() {
        try {
            CovidDAO dao = new CovidDAO();
            List<Object[]> rows = dao.getRegionComparison(); // each Object[] = { region_name, total_cases }

            if (rows == null || rows.isEmpty()) {
                JOptionPane.showMessageDialog(this, "No region comparison data available.");
                return;
            }

            DefaultCategoryDataset dataset = new DefaultCategoryDataset();
            for (Object[] r : rows) {
                String regionName = (String) r[0];
                Number totalCases = (Number) r[1];
                dataset.addValue(totalCases.doubleValue(), "Total Cases", regionName);
            }

            JFreeChart barChart = ChartFactory.createBarChart(
                    "Region-wise Total Cases",
                    "Region",
                    "Total Cases",
                    dataset,
                    PlotOrientation.VERTICAL,
                    true, true, false
            );

            ChartPanel chartPanel = new ChartPanel(barChart);
            chartPanel.setPreferredSize(new Dimension(1000, 500));
            JFrame frame = new JFrame("Region Comparison");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.add(chartPanel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading region comparison: " + ex.getMessage());
        }
    }

    private void showStackedCasesVsRecoveries(int regionId) {
        try {
            CovidDAO dao = new CovidDAO();
            List<CovidDAO.DailyStats> list = dao.getAllRegionDailyTotals();

            DefaultCategoryDataset dataset = new DefaultCategoryDataset();
            for (CovidDAO.DailyStats ds : list) {
                String date = ds.date.toString();
                dataset.addValue(ds.newCases, "New Cases", date);
                dataset.addValue(ds.recoveries, "Recoveries", date);
            }

            JFreeChart chart = ChartFactory.createStackedBarChart(
                    "COVID-19 New Cases vs Recoveries (All Regions Combined)",
                    "Date",
                    "Number of People",
                    dataset,
                    PlotOrientation.VERTICAL,
                    true, true, false
            );

            ChartFrame frame = new ChartFrame("Stacked Bar Chart", chart);
            frame.pack();
            frame.setVisible(true);

        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Error loading chart: " + e.getMessage());
        }
    }

    private void showCfrAndPeakInfo(int regionId) {
        try {
            CovidDAO dao = new CovidDAO();
            List<CovidDAO.DailyStats> stats = dao.getDailyStats(regionId);
            List<Double> cfr = dao.computeCfr(stats);
            CovidDAO.DailyStats peak = dao.getPeakDay(stats);

            double latestCfr = cfr.get(cfr.size() - 1);
            String msg = String.format(
                    "Region ID: %d%nLatest Case Fatality Rate: %.2f%%%nPeak Day: %s (%d new cases)",
                    regionId,
                    latestCfr,
                    peak.date.toString(),
                    peak.newCases
            );
            JOptionPane.showMessageDialog(null, msg, "CFR and Peak Info", JOptionPane.INFORMATION_MESSAGE);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }


    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new DashboardDemo().setVisible(true));
    }

}

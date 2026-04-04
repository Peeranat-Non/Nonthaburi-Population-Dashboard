import java.awt.*;
import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.FontUIResource;
import javax.swing.table.*;

public class APInonthaburi {

    // ── MVC Contracts ────────────────────────────────────────────
    interface DashboardControllerActions {
        void initializeData();
        void reloadData();
        void clearData();
        void applyFilters(String searchText, String yearFilter, String districtFilter, String areaFilter, String sexFilter);
        void addRowData(String[] newRow);
        void removeRowData(String[] rowToRemove);
    }

    static class PopulationModel {
        private final List<String[]> allRows = new ArrayList<>();

        List<String[]> getAllRows() {
            return new ArrayList<>(allRows);
        }

        int size() {
            return allRows.size();
        }

        void setRows(List<String[]> rows) {
            allRows.clear();
            allRows.addAll(rows);
        }

        void clear() {
            allRows.clear();
        }

        void addRow(String[] row) {
            allRows.add(row);
        }

        void removeRow(String[] row) {
            allRows.remove(row);
        }

        List<String[]> filterRows(String searchText, String yearFilter, String districtFilter, String areaFilter, String sexFilter) {
            return allRows.stream()
                .filter(r -> {
                    if (!yearFilter.equals("ทั้งหมด") && !r[COL_YEAR].trim().equals(yearFilter)) return false;
                    if (!districtFilter.equals("ทั้งหมด") && !r[COL_DISTRICT].trim().equals(districtFilter)) return false;
                    if (!areaFilter.equals("ทั้งหมด") && !r[COL_AREA].trim().equals(areaFilter)) return false;
                    if (!sexFilter.equals("ทั้งหมด") && !r[COL_SEX].trim().equals(sexFilter)) return false;
                    if (!searchText.isBlank()) {
                        String q = searchText.trim().toLowerCase();
                        return r[COL_DISTRICT].toLowerCase().contains(q) || r[COL_AREA].toLowerCase().contains(q)
                            || r[COL_AGE].toLowerCase().contains(q) || r[COL_SEX].toLowerCase().contains(q);
                    }
                    return true;
                })
                .collect(Collectors.toList());
        }
    }

    static class PopulationController implements DashboardControllerActions {
        private final PopulationModel model;
        private final NonthaburiDashboard view;

        private String currentSearchText = "";
        private String currentYearFilter = "ทั้งหมด";
        private String currentDistrictFilter = "ทั้งหมด";
        private String currentAreaFilter = "ทั้งหมด";
        private String currentSexFilter = "ทั้งหมด";

        PopulationController(PopulationModel model, NonthaburiDashboard view) {
            this.model = model;
            this.view = view;
        }

        @Override
        public void initializeData() {
            JDialog loadingDialog = view.showLoading("กำลังโหลดข้อมูลจากเว็บไซต์...");
            SwingWorker<List<String[]>, Void> worker = new SwingWorker<>() {
                @Override
                protected List<String[]> doInBackground() {
                    return loadDataFromAPI();
                }

                @Override
                protected void done() {
                    try {
                        loadingDialog.dispose();
                        List<String[]> rows = get();
                        if (rows == null || rows.isEmpty()) {
                            rows = loadDummyData();
                        }
                        model.setRows(rows);
                        view.setSourceData(model.getAllRows());
                        applyFilters("", "ทั้งหมด", "ทั้งหมด", "ทั้งหมด", "ทั้งหมด");
                    } catch (Exception e) {
                        loadingDialog.dispose();
                        view.showError("เกิดข้อผิดพลาด: " + e.getMessage());
                    }
                }
            };
            worker.execute();
        }

        @Override
        public void reloadData() {
            JDialog loadingDialog = view.showLoading("กำลังโหลดข้อมูลจากเว็บไซต์ใหม่...");
            SwingWorker<List<String[]>, Void> worker = new SwingWorker<>() {
                @Override
                protected List<String[]> doInBackground() {
                    return loadDataFromAPI();
                }

                @Override
                protected void done() {
                    try {
                        loadingDialog.dispose();
                        List<String[]> rows = get();
                        if (rows == null || rows.isEmpty()) {
                            rows = loadDummyData();
                            view.showWarning("ไม่สามารถเชื่อมต่อ API ได้ โหลดข้อมูลตัวอย่างแทน");
                        } else {
                            view.showInfo(String.format("โหลดข้อมูลสำเร็จ %,d รายการ", rows.size()));
                        }

                        model.setRows(rows);
                        view.setSourceData(model.getAllRows());
                        applyFilters("", "ทั้งหมด", "ทั้งหมด", "ทั้งหมด", "ทั้งหมด");
                    } catch (Exception e) {
                        loadingDialog.dispose();
                        view.showError("เกิดข้อผิดพลาด: " + e.getMessage());
                    }
                }
            };
            worker.execute();
        }

        @Override
        public void clearData() {
            model.clear();
            view.setSourceData(model.getAllRows());
            applyFilters("", "ทั้งหมด", "ทั้งหมด", "ทั้งหมด", "ทั้งหมด");
        }

        @Override
        public void applyFilters(String searchText, String yearFilter, String districtFilter, String areaFilter, String sexFilter) {
            currentSearchText = searchText;
            currentYearFilter = yearFilter;
            currentDistrictFilter = districtFilter;
            currentAreaFilter = areaFilter;
            currentSexFilter = sexFilter;

            List<String[]> filtered = model.filterRows(
                currentSearchText,
                currentYearFilter,
                currentDistrictFilter,
                currentAreaFilter,
                currentSexFilter
            );
            view.syncDistrictSelection(currentDistrictFilter);
            view.render(filtered, model.size());
        }

        @Override
        public void addRowData(String[] newRow) {
            model.addRow(newRow);
            view.setSourceData(model.getAllRows());
            applyFilters(currentSearchText, currentYearFilter, currentDistrictFilter, currentAreaFilter, currentSexFilter);
        }

        @Override
        public void removeRowData(String[] rowToRemove) {
            model.removeRow(rowToRemove);
            view.setSourceData(model.getAllRows());
            applyFilters(currentSearchText, currentYearFilter, currentDistrictFilter, currentAreaFilter, currentSexFilter);
        }
    }

    // ── ฟังก์ชันสแกนหาฟอนต์ภาษาไทย ─────────────────────────────
    static String getBestThaiFont() {
        String[] preferredFonts = {"Tahoma", "Leelawadee UI", "Sarabun", "Leelawadee", "Arial Unicode MS", "SansSerif"};
        String[] availableFonts = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        List<String> availableList = Arrays.asList(availableFonts);
        for (String f : preferredFonts) {
            if (availableList.contains(f)) return f;
        }
        return Font.SANS_SERIF;
    }

    // ── Design Tokens ─────────────────────────────────────────────
    static final Color BG_PAGE        = new Color(0xF7F8FC);
    static final Color BG_CARD        = Color.WHITE;
    static final Color ACCENT_BLUE    = new Color(0x4F7EF7);
    static final Color ACCENT_PURPLE  = new Color(0x9B6FF5);
    static final Color ACCENT_PINK    = new Color(0xF76F8E);
    static final Color ACCENT_TEAL    = new Color(0x3ECFB2);
    static final Color ACCENT_ORANGE  = new Color(0xF97316);
    static final Color TEXT_PRIMARY   = new Color(0x1E2A3A);
    static final Color TEXT_SECONDARY = new Color(0x7A8899);
    static final Color BORDER_COLOR   = new Color(0xE5E8F0);
    static final Color MALE_COLOR     = new Color(0x4F7EF7);
    static final Color FEMALE_COLOR   = new Color(0xF76F8E);
    static final Color LIST_SELECTED_BG   = new Color(0xEEF2FF);
    static final Color LIST_SELECTED_FG   = new Color(0x4F7EF7);

    static final String SYS_FONT  = getBestThaiFont();
    static final Font FONT_TITLE  = new Font(SYS_FONT, Font.BOLD,  20);
    static final Font FONT_LABEL  = new Font(SYS_FONT, Font.BOLD,  13);
    static final Font FONT_BODY   = new Font(SYS_FONT, Font.PLAIN, 13);
    static final Font FONT_SMALL  = new Font(SYS_FONT, Font.PLAIN, 11);
    static final Font FONT_NUM    = new Font(SYS_FONT, Font.BOLD,  26);
    static final Font FONT_SUB    = new Font(SYS_FONT, Font.PLAIN, 12);

    // ── Column indices ──────────
    static final int COL_YEAR     = 0;
    static final int COL_PROVINCE = 1;
    static final int COL_ZONE     = 2;
    static final int COL_AREA     = 3;
    static final int COL_DISTRICT = 4;
    static final int COL_AGE      = 5;
    static final int COL_SEX      = 6;
    static final int COL_COUNT    = 7;

    public static void setGlobalFont(FontUIResource f) {
        Enumeration<Object> keys = UIManager.getDefaults().keys();
        while (keys.hasMoreElements()) {
            Object key = keys.nextElement();
            Object value = UIManager.get(key);
            if (value instanceof FontUIResource) {
                UIManager.put(key, f);
            }
        }
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            setGlobalFont(new FontUIResource(new Font(SYS_FONT, Font.PLAIN, 13)));
        } catch (Exception e) {
            System.err.println("L&F error: " + e.getMessage());
        }

        SwingUtilities.invokeLater(() -> {
            NonthaburiDashboard view = new NonthaburiDashboard();
            PopulationModel model = new PopulationModel();
            PopulationController controller = new PopulationController(model, view);

            view.setController(controller);
            view.setVisible(true);
            controller.initializeData();
        });
    }

    static List<String[]> loadDataFromAPI() {
        List<String[]> rows = new ArrayList<>();
        String apiKey = "NgyM4fKz44rJTfTJId7mJX64m1RRPtF6";
        String url = "https://data.go.th/api/3/action/datastore_search?resource_id=b26f775b-1e7f-48b0-93c9-fdadb671fe19&limit=10000";
        try {
            HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url)).header("Accept", "application/json").GET().build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            String json = response.body();

            if (response.statusCode() != 200) return rows;

            int recordsStart = json.indexOf("\"records\"");
            if (recordsStart == -1) return rows;
            int arrayStart = json.indexOf("[", recordsStart);
            int arrayEnd = json.lastIndexOf("]");

            if (arrayStart != -1 && arrayEnd != -1) {
                String arrayString = json.substring(arrayStart, arrayEnd + 1);
                Matcher objMatcher = Pattern.compile("\\{([^}]+)\\}").matcher(arrayString);

                while (objMatcher.find()) {
                    String objStr = objMatcher.group(1);
                    String year     = extractJsonField(objStr, "ปี_ทศ", "ปี", "year", "YEAR");
                    String province = extractJsonField(objStr, "จังหวัด", "province", "PROVINCE");
                    String zone     = extractJsonField(objStr, "เขตการปกครอง", "เขตปกครอง", "zone");
                    String area     = extractJsonField(objStr, "พื้นที่", "area");
                    String district = extractJsonField(objStr, "อำเภอ", "district");
                    String age      = extractJsonField(objStr, "อายุ", "age");
                    String sex      = extractJsonField(objStr, "เพศ", "sex");
                    String count    = extractJsonField(objStr, "จำนวน", "count", "TOTAL");

                    if (province.equals("-") || province.trim().isEmpty() || province.equalsIgnoreCase("null")) {
                        province = "นนทบุรี";
                    }

                    try {
                        Integer.parseInt(count.trim());
                        rows.add(new String[]{year, province, zone, area, district, age, sex, count});
                    } catch (NumberFormatException ignored) {}
                }
            }
        } catch (Exception e) {
            System.err.println("API Request Error: " + e.getMessage());
        }
        return rows;
    }

    static String extractJsonField(String jsonObj, String... possibleKeys) {
        for (String key : possibleKeys) {
            Pattern p = Pattern.compile("\"" + key + "\"\\s*:\\s*(?:\"([^\"]*)\"|([^\",}]+))");
            Matcher m = p.matcher(jsonObj);
            if (m.find()) return m.group(1) != null ? m.group(1).trim() : m.group(2).trim();
        }
        return "-";
    }

    static List<String[]> loadDummyData() {
        List<String[]> rows = new ArrayList<>();
        String path = "6668people.csv";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(path), StandardCharsets.UTF_8))) {
            String line; boolean firstLine = true;
            while ((line = br.readLine()) != null) {
                if (firstLine) { firstLine = false; line = line.replaceAll("^\uFEFF", ""); continue; }
                String[] cols = line.split(",", -1);
                if (cols.length < 8) continue;
                if (cols[COL_PROVINCE].trim().equals("-") || cols[COL_PROVINCE].trim().isEmpty()) {
                    cols[COL_PROVINCE] = "นนทบุรี";
                }
                try { Integer.parseInt(cols[COL_COUNT].trim()); rows.add(cols); } catch (NumberFormatException ignored) { }
            }
        } catch (IOException e) {
            String[][] sample = {
                {"2566","นนทบุรี","นอกเขตปกครอง","อำเภอเมืองนนทบุรี","อำเภอเมืองนนทบุรี","อายุน้อยกว่า 1 ปี","ชาย","207"},
                {"2566","นนทบุรี","นอกเขตปกครอง","อำเภอเมืองนนทบุรี","อำเภอเมืองนนทบุรี","อายุน้อยกว่า 1 ปี","หญิง","195"},
                {"2566","นนทบุรี","นอกเขตปกครอง","อำเภอเมืองนนทบุรี","อำเภอเมืองนนทบุรี","อายุ 20 ปี","ชาย","350"},
                {"2567","นนทบุรี","ในเขตปกครอง","อำเภอบางกรวย","อำเภอบางกรวย","อายุ 30 ปี","หญิง","420"},
                {"2567","นนทบุรี","ในเขตปกครอง","อำเภอบางบัวทอง","อำเภอบางบัวทอง","อายุ 45 ปี","ชาย","512"},
            };
            for (String[] r : sample) rows.add(r);
        }
        return rows;
    }

    // ══════════════════════════════════════════════════════════════
    //  NonthaburiDashboard
    // ══════════════════════════════════════════════════════════════
    static class NonthaburiDashboard extends JFrame {
        private List<String[]> allRows = new ArrayList<>();

        private SummaryPanel      summaryPanel;
        public  SearchFilterPanel filterPanel;
        private DataTablePanel    tablePanel;
        private BarChartPanel     barChartPanel;
        private PieChartPanel     pieChartPanel;
        private DistrictListPanel districtListPanel;
        private DashboardControllerActions controller;

        NonthaburiDashboard() {
            setTitle("ข้อมูลประชากรจังหวัดนนทบุรี — Dashboard");
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            setMinimumSize(new Dimension(1280, 800));
            setSize(1480, 900);
            setLocationRelativeTo(null);
            getContentPane().setBackground(BG_PAGE);
            buildUI();
        }

        private void buildUI() {
            setLayout(new BorderLayout(0, 0));
            add(buildHeader(), BorderLayout.NORTH);

            JPanel outerBody = new JPanel(new BorderLayout(12, 0));
            outerBody.setOpaque(false);
            outerBody.setBorder(new EmptyBorder(16, 20, 20, 20));

            districtListPanel = new DistrictListPanel(this::onDistrictListSelect);
            outerBody.add(districtListPanel, BorderLayout.WEST);

            JPanel body = new JPanel(new BorderLayout(0, 16));
            body.setOpaque(false);

            filterPanel = new SearchFilterPanel((searchText, yearFilter, districtFilter, areaFilter, sexFilter) -> {
                if (controller != null) {
                    controller.applyFilters(searchText, yearFilter, districtFilter, areaFilter, sexFilter);
                }
            });
            body.add(filterPanel, BorderLayout.NORTH);

            JPanel center = new JPanel(new BorderLayout(0, 16));
            center.setOpaque(false);

            summaryPanel = new SummaryPanel();
            center.add(summaryPanel, BorderLayout.NORTH);

            JPanel chartsRow = new JPanel(new GridLayout(1, 2, 16, 0));
            chartsRow.setOpaque(false);
            barChartPanel = new BarChartPanel();
            pieChartPanel = new PieChartPanel();
            chartsRow.add(barChartPanel);
            chartsRow.add(pieChartPanel);
            chartsRow.setPreferredSize(new Dimension(0, 280));
            center.add(chartsRow, BorderLayout.CENTER);

            tablePanel = new DataTablePanel(this);
            tablePanel.setPreferredSize(new Dimension(0, 370));
            center.add(tablePanel, BorderLayout.SOUTH);

            JScrollPane scrollPane = new JScrollPane(center);
            scrollPane.setBorder(null);
            scrollPane.getVerticalScrollBar().setUnitIncrement(16);
            scrollPane.setOpaque(false);
            scrollPane.getViewport().setOpaque(false);
            body.add(scrollPane, BorderLayout.CENTER);

            outerBody.add(body, BorderLayout.CENTER);
            add(outerBody, BorderLayout.CENTER);
        }

        private JPanel buildHeader() {
            JPanel header = new JPanel(new BorderLayout());
            header.setBackground(BG_CARD);
            header.setBorder(new CompoundBorder(
                    new MatteBorder(0, 0, 1, 0, BORDER_COLOR),
                    new EmptyBorder(14, 24, 14, 24)));

            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            left.setOpaque(false);
            JLabel title = new JLabel("ข้อมูลประชากรจังหวัดนนทบุรี");
            title.setFont(FONT_TITLE);
            title.setForeground(TEXT_PRIMARY);
            left.add(title);
            header.add(left, BorderLayout.WEST);

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            right.setOpaque(false);

            JButton btnReload = makeHeaderButton("รีโหลดข้อมูล", ACCENT_BLUE, Color.WHITE);
            JButton btnClear  = makeHeaderButton("เคลียร์ข้อมูล", new Color(0xFEE2E2), new Color(0xEF4444));

            btnReload.addActionListener(e -> {
                if (controller != null) controller.reloadData();
            });
            btnClear.addActionListener(e -> clearData());

            right.add(btnReload);
            right.add(btnClear);
            header.add(right, BorderLayout.EAST);

            return header;
        }

        //ปุ่มสำหรับ Header/
        private JButton makeHeaderButton(String text, Color bg, Color fg) {
            JButton b = new JButton(text);
            b.setBackground(bg);
            b.setForeground(fg);
            b.setFont(FONT_LABEL);
            b.setOpaque(true);
            b.setBorderPainted(false);
            b.setFocusPainted(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.setBorder(new EmptyBorder(8, 16, 8, 16));
            return b;
        }

        void setController(DashboardControllerActions controller) {
            this.controller = controller;
        }

        JDialog showLoading(String message) {
            JDialog loadingDialog = new JDialog(this, "กำลังโหลด", false);
            loadingDialog.setUndecorated(true);
            JLabel lblLoading = new JLabel(message, SwingConstants.CENTER);
            lblLoading.setFont(FONT_LABEL);
            lblLoading.setBorder(new EmptyBorder(20, 40, 20, 40));
            loadingDialog.add(lblLoading);
            loadingDialog.pack();
            loadingDialog.setLocationRelativeTo(this);
            loadingDialog.setVisible(true);
            return loadingDialog;
        }

        void showInfo(String msg) {
            JOptionPane.showMessageDialog(this, msg, "สำเร็จ", JOptionPane.INFORMATION_MESSAGE);
        }

        void showWarning(String msg) {
            JOptionPane.showMessageDialog(this, msg, "แจ้งเตือน", JOptionPane.WARNING_MESSAGE);
        }

        void showError(String msg) {
            JOptionPane.showMessageDialog(this, msg, "ข้อผิดพลาด", JOptionPane.ERROR_MESSAGE);
        }

        void setSourceData(List<String[]> rows) {
            this.allRows = rows;
            filterPanel.initOptions(allRows);
            districtListPanel.updateDistricts(allRows);
        }

        void syncDistrictSelection(String districtFilter) {
            districtListPanel.syncSelection(districtFilter);
        }

        void render(List<String[]> filteredRows, int totalAll) {
            summaryPanel.update(filteredRows, totalAll);
            tablePanel.update(filteredRows);
            barChartPanel.update(filteredRows);
            pieChartPanel.update(filteredRows);
        }

        //รีโหลดข้อมูลจาก API ใหม่ทั้งหมด
        public void reloadData() {
            if (controller != null) {
                controller.reloadData();
            }
        }

        //เคลียร์ข้อมูลทั้งหมดออกจาก dashboard
        public void clearData() {
            int confirm = JOptionPane.showConfirmDialog(this,
                "คุณต้องการล้างข้อมูลทั้งหมดออกจากหน้าจอใช่หรือไม่?\n(กด 'รีโหลดข้อมูล' เพื่อดึงข้อมูลกลับมา)",
                "ยืนยันการเคลียร์ข้อมูล",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
            if (confirm == JOptionPane.YES_OPTION) {
                if (controller != null) {
                    controller.clearData();
                }
            }
        }

        private void onDistrictListSelect(String districtName) {
            filterPanel.setDistrictFilter(districtName);
            filterPanel.fireFilter();
        }

        public void addRowData(String[] newRow) {
            if (controller != null) {
                controller.addRowData(newRow);
            }
        }

        public void removeRowData(String[] rowToRemove) {
            if (controller != null) {
                controller.removeRowData(rowToRemove);
            }
        }

    }

    // ══════════════════════════════════════════════════════════════
    //  DistrictListPanel  (JList sidebar)
    // ══════════════════════════════════════════════════════════════
    static class DistrictListPanel extends JPanel {

        interface SelectCallback { void onSelect(String districtName); }

        private final SelectCallback callback;
        private final DefaultListModel<DistrictItem> listModel = new DefaultListModel<>();
        private final JList<DistrictItem> jList;
        private boolean suppressEvent = false;

        static class DistrictItem {
            final String name;
            final int    recordCount;
            DistrictItem(String name, int count) { this.name = name; this.recordCount = count; }
            @Override public String toString() { return name; }
        }

        DistrictListPanel(SelectCallback callback) {
            this.callback = callback;
            setOpaque(false);
            setLayout(new BorderLayout(0, 6));
            setPreferredSize(new Dimension(185, 0));

            JLabel titleLbl = new JLabel("เลือกอำเภอ");
            titleLbl.setFont(FONT_LABEL);
            titleLbl.setForeground(TEXT_PRIMARY);
            titleLbl.setBorder(new EmptyBorder(0, 4, 6, 0));
            add(titleLbl, BorderLayout.NORTH);

            jList = new JList<>(listModel);
            jList.setFont(FONT_BODY);
            jList.setBackground(BG_CARD);
            jList.setForeground(TEXT_PRIMARY);
            jList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            jList.setFixedCellHeight(40);
            jList.setBorder(null);
            jList.setCellRenderer(new DistrictCellRenderer());

            jList.addListSelectionListener(e -> {
                if (e.getValueIsAdjusting() || suppressEvent) return;
                DistrictItem selected = jList.getSelectedValue();
                if (selected != null) {
                    this.callback.onSelect(selected.name);
                }
            });

            JScrollPane sp = new JScrollPane(jList);
            sp.setBorder(new LineBorder(BORDER_COLOR, 1, true));
            sp.setBackground(BG_CARD);
            sp.getViewport().setBackground(BG_CARD);
            sp.getVerticalScrollBar().setUnitIncrement(12);
            sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

            JPanel card = createCard();
            card.setLayout(new BorderLayout());
            card.add(sp, BorderLayout.CENTER);

            JButton btnAll = new JButton("แสดงทั้งหมด");
            btnAll.setFont(FONT_SMALL);
            btnAll.setForeground(TEXT_SECONDARY);
            btnAll.setBackground(BG_PAGE);
            btnAll.setBorderPainted(false);
            btnAll.setOpaque(true);
            btnAll.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btnAll.addActionListener(e -> {
                suppressEvent = true;
                jList.clearSelection();
                suppressEvent = false;
                this.callback.onSelect("ทั้งหมด");
            });

            add(card,   BorderLayout.CENTER);
            add(btnAll, BorderLayout.SOUTH);
        }

        void updateDistricts(List<String[]> allRows) {
            String prevSelected = jList.getSelectedValue() != null
                    ? jList.getSelectedValue().name : null;

            Map<String, Integer> countMap = new LinkedHashMap<>();
            for (String[] r : allRows) {
                String d = r[COL_DISTRICT].trim();
                countMap.merge(d, 1, Integer::sum);
            }

            suppressEvent = true;
            listModel.clear();
            countMap.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> listModel.addElement(new DistrictItem(e.getKey(), e.getValue())));

            if (prevSelected != null) {
                for (int i = 0; i < listModel.size(); i++) {
                    if (listModel.get(i).name.equals(prevSelected)) {
                        jList.setSelectedIndex(i);
                        break;
                    }
                }
            }
            suppressEvent = false;
        }

        void syncSelection(String districtFilter) {
            suppressEvent = true;
            if (districtFilter.equals("ทั้งหมด")) {
                jList.clearSelection();
            } else {
                for (int i = 0; i < listModel.size(); i++) {
                    if (listModel.get(i).name.equals(districtFilter)) {
                        jList.setSelectedIndex(i);
                        jList.ensureIndexIsVisible(i);
                        break;
                    }
                }
            }
            suppressEvent = false;
        }
    }

    // ── Custom JList cell renderer ────────────────────────────────
    static class DistrictCellRenderer extends JPanel implements ListCellRenderer<APInonthaburi.DistrictListPanel.DistrictItem> {
        private final JLabel nameLabel  = new JLabel();
        private final JLabel countBadge = new JLabel();

        DistrictCellRenderer() {
            setLayout(new BorderLayout(8, 0));
            setBorder(new EmptyBorder(4, 10, 4, 10));
            setOpaque(true);
            nameLabel.setFont(FONT_BODY);
            countBadge.setFont(new Font(SYS_FONT, Font.BOLD, 11));
            countBadge.setHorizontalAlignment(SwingConstants.RIGHT);
            add(nameLabel,  BorderLayout.CENTER);
            add(countBadge, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(
                JList<? extends APInonthaburi.DistrictListPanel.DistrictItem> list,
                APInonthaburi.DistrictListPanel.DistrictItem value,
                int index, boolean isSelected, boolean cellHasFocus) {

            nameLabel.setText(value.name.replace("อำเภอ", "อ.").replace("เขต", "เขต "));
            countBadge.setText(String.format("%,d", value.recordCount));

            if (isSelected) {
                setBackground(LIST_SELECTED_BG);
                nameLabel.setForeground(LIST_SELECTED_FG);
                countBadge.setForeground(LIST_SELECTED_FG);
            } else {
                setBackground(index % 2 == 0 ? BG_CARD : new Color(0xFAFBFF));
                nameLabel.setForeground(TEXT_PRIMARY);
                countBadge.setForeground(TEXT_SECONDARY);
            }
            return this;
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  SearchFilterPanel
    // ══════════════════════════════════════════════════════════════
    static class SearchFilterPanel extends JPanel {
        interface FilterCallback { void onFilter(String search, String year, String district, String area, String sex); }
        private final FilterCallback callback;
        private JTextField  searchField;
        private JComboBox<String> cbYear, cbArea, cbSex;
        private List<String[]> allDataRows = new ArrayList<>();
        private boolean isUpdatingCombos = false;
        private String currentDistrictFilter = "ทั้งหมด";

        SearchFilterPanel(FilterCallback callback) {
            this.callback = callback;
            setOpaque(false); setLayout(new BorderLayout(0, 0)); buildUI();
        }

        private void buildUI() {
            JPanel card = createCard(); card.setLayout(new FlowLayout(FlowLayout.LEFT, 12, 10));
            searchField = new JTextField(15);
            searchField.setPreferredSize(new Dimension(150, 36));
            searchField.setFont(FONT_BODY);
            searchField.addActionListener(e -> fireFilter());

            cbYear = makeCombo(new String[]{"ทั้งหมด"}, 100);
            cbArea = makeCombo(new String[]{"ทั้งหมด"}, 200);
            cbSex  = makeCombo(new String[]{"ทั้งหมด", "ชาย", "หญิง"}, 80);

            JButton btnSearch = makeButton("ค้นหา", ACCENT_BLUE, Color.WHITE);
            JButton btnReset  = makeButton("รีเซ็ตตัวกรอง", BG_PAGE, TEXT_SECONDARY);
            btnSearch.addActionListener(e -> fireFilter());
            btnReset.addActionListener(e -> resetFilters());

            card.add(makeLabel("ค้นหา:"));  card.add(searchField);
            card.add(makeLabel("ปี:"));     card.add(cbYear);
            card.add(makeLabel("พื้นที่:")); card.add(cbArea);
            card.add(makeLabel("เพศ:"));    card.add(cbSex);
            card.add(btnSearch); card.add(btnReset);
            add(card, BorderLayout.CENTER);
        }

        private JLabel makeLabel(String text) {
            JLabel l = new JLabel(text); l.setFont(FONT_LABEL); l.setForeground(TEXT_PRIMARY); return l;
        }

        void initOptions(List<String[]> rows) {
            this.allDataRows = rows;
            isUpdatingCombos = true;
            String currY = cbYear.getSelectedItem() != null ? cbYear.getSelectedItem().toString() : "ทั้งหมด";

            String[] years = Stream.concat(Stream.of("ทั้งหมด"),
                rows.stream().map(r -> r[COL_YEAR].trim()).distinct().sorted())
                .toArray(String[]::new);

            cbYear.setModel(new DefaultComboBoxModel<>(years));
            cbYear.setSelectedItem(currY);
            isUpdatingCombos = false;
            updateAreaDropdown();
        }

        //อัพเดต cbArea ตาม district ที่เลือกใน JList
        private void updateAreaDropdown() {
            isUpdatingCombos = true;
            String currA = cbArea.getSelectedItem() != null ? cbArea.getSelectedItem().toString() : "ทั้งหมด";

            Stream<String[]> stream = allDataRows.stream();
            if (!currentDistrictFilter.equals("ทั้งหมด")) {
                stream = stream.filter(r -> r[COL_DISTRICT].trim().equals(currentDistrictFilter));
            }
            String[] areas = Stream.concat(Stream.of("ทั้งหมด"),
                stream.map(r -> r[COL_AREA].trim()).distinct().sorted())
                .toArray(String[]::new);
            cbArea.setModel(new DefaultComboBoxModel<>(areas));
            boolean found = Arrays.asList(areas).contains(currA);
            cbArea.setSelectedItem(found ? currA : "ทั้งหมด");
            isUpdatingCombos = false;
        }

        public void fireFilter() {
            callback.onFilter(
                searchField.getText(),
                (String) cbYear.getSelectedItem(),
                currentDistrictFilter,
                (String) cbArea.getSelectedItem(),
                (String) cbSex.getSelectedItem()
            );
        }

        public void setDistrictFilter(String districtName) {
            currentDistrictFilter = districtName;
            updateAreaDropdown();
        }

        public void resetFilters() {
            isUpdatingCombos = true;
            searchField.setText("");
            currentDistrictFilter = "ทั้งหมด";
            if (cbYear.getItemCount() > 0) cbYear.setSelectedIndex(0);
            if (cbSex.getItemCount()  > 0) cbSex.setSelectedIndex(0);
            isUpdatingCombos = false;
            updateAreaDropdown();
            if (cbArea.getItemCount() > 0) cbArea.setSelectedIndex(0);
            fireFilter();
        }

        private JComboBox<String> makeCombo(String[] items, int width) {
            JComboBox<String> cb = new JComboBox<>(items);
            cb.setPreferredSize(new Dimension(width, 36)); cb.setFont(FONT_BODY); return cb;
        }

        private JButton makeButton(String text, Color bg, Color fg) {
            JButton b = new JButton(text); b.setBackground(bg); b.setForeground(fg);
            b.setFont(FONT_LABEL); b.setOpaque(true); b.setBorderPainted(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b;
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  SummaryPanel & StatCard
    // ══════════════════════════════════════════════════════════════
    static class SummaryPanel extends JPanel {
        private StatCard cardTotal, cardMale, cardFemale, cardDistrict;
        SummaryPanel() {
            setOpaque(false); setLayout(new GridLayout(1, 4, 16, 0)); setPreferredSize(new Dimension(0, 110));
            cardTotal    = new StatCard("รายการที่แสดง",  "0", "รายการ", ACCENT_BLUE);
            cardMale     = new StatCard("ประชากรชาย",     "0", "คน",     ACCENT_BLUE);
            cardFemale   = new StatCard("ประชากรหญิง",    "0", "คน",     ACCENT_PINK);
            cardDistrict = new StatCard("จำนวนอำเภอ",     "0", "อำเภอ",  ACCENT_TEAL);
            add(cardTotal); add(cardMale); add(cardFemale); add(cardDistrict);
        }
        void update(List<String[]> rows, int totalAll) {
            long male   = rows.stream().filter(r -> r[COL_SEX].trim().equals("ชาย"))  .mapToLong(r -> pLong(r[COL_COUNT])).sum();
            long female = rows.stream().filter(r -> r[COL_SEX].trim().equals("หญิง")).mapToLong(r -> pLong(r[COL_COUNT])).sum();
            long dist   = rows.stream().map(r -> r[COL_DISTRICT].trim()).distinct().count();
            cardTotal.setValue(String.format("%,d", rows.size()), "(จาก " + String.format("%,d", totalAll) + ")");
            cardMale.setValue(String.format("%,d", male), "คน");
            cardFemale.setValue(String.format("%,d", female), "คน");
            cardDistrict.setValue(String.valueOf(dist), "อำเภอ");
        }
        private long pLong(String s) { try { return Long.parseLong(s.trim()); } catch (Exception e) { return 0; } }
    }

    static class StatCard extends JPanel {
        JLabel numLabel, subLabel; Color accent;
        StatCard(String title, String num, String sub, Color accent) {
            this.accent = accent; setBackground(BG_CARD); setBorder(new EmptyBorder(14, 18, 14, 18));
            setLayout(new BorderLayout(8, 0));
            JPanel center = new JPanel(); center.setOpaque(false); center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
            JLabel titleLabel = new JLabel(title); titleLabel.setForeground(TEXT_SECONDARY); titleLabel.setFont(FONT_SMALL);
            numLabel = new JLabel(num); numLabel.setFont(FONT_NUM); numLabel.setForeground(accent);
            subLabel = new JLabel(sub); subLabel.setForeground(TEXT_SECONDARY); subLabel.setFont(FONT_SUB);
            center.add(titleLabel); center.add(numLabel); center.add(subLabel); add(center, BorderLayout.CENTER);
        }
        void setValue(String num, String sub) { numLabel.setText(num); subLabel.setText(sub); repaint(); }
    }

    // ══════════════════════════════════════════════════════════════
    //  DataTablePanel
    // ══════════════════════════════════════════════════════════════
    static class DataTablePanel extends JPanel {

        private final String[] COL_NAMES = { "#", "ปี", "จังหวัด", "อำเภอ", "พื้นที่", "อายุ", "เพศ", "จำนวน (คน)" };
        private DefaultTableModel tableModel;
        private JTable table;
        private JLabel countLabel;
        private int currentLimit = 500;
        private List<String[]> currentRows = new ArrayList<>();
        private NonthaburiDashboard dashboard;

        DataTablePanel(NonthaburiDashboard dashboard) {
            this.dashboard = dashboard;
            setOpaque(false);
            setLayout(new BorderLayout(0, 8));

            JPanel card = createCard();
            card.setLayout(new BorderLayout(0, 10));

            JPanel actionToolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actionToolbar.setOpaque(false);

            JButton btnAdd    = createActionButton("เพิ่ม",  new Color(0x10B981), Color.WHITE);
            JButton btnDelete = createActionButton("ลบ",     new Color(0xEF4444), Color.WHITE);
            JButton btnExcel  = createActionButton("Excel",  new Color(0x059669), Color.WHITE);

            actionToolbar.add(btnAdd);
            actionToolbar.add(btnDelete);
            actionToolbar.add(Box.createHorizontalStrut(20));
            actionToolbar.add(btnExcel);

            JPanel tableHeader = new JPanel(new BorderLayout());
            tableHeader.setOpaque(false);

            JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            rightPanel.setOpaque(false);
            int[] options = {100, 500, 1000, 5000};
            for (int opt : options) {
                JButton btn = new JButton(String.valueOf(opt)); btn.setFocusPainted(false); btn.setFont(FONT_BODY);
                btn.addActionListener(e -> { currentLimit = opt; update(currentRows); });
                rightPanel.add(btn);
            }
            JButton btnAll = new JButton("ทั้งหมด"); btnAll.setFocusPainted(false); btnAll.setFont(FONT_BODY);
            btnAll.addActionListener(e -> { currentLimit = -1; update(currentRows); });
            rightPanel.add(btnAll);

            countLabel = new JLabel("0 รายการ");
            countLabel.setFont(FONT_SMALL); countLabel.setForeground(ACCENT_BLUE);
            rightPanel.add(countLabel);

            tableHeader.add(actionToolbar, BorderLayout.WEST);
            tableHeader.add(rightPanel,    BorderLayout.EAST);
            card.add(tableHeader, BorderLayout.NORTH);

            tableModel = new DefaultTableModel(COL_NAMES, 0) {
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
            table = new JTable(tableModel);
            table.setFont(FONT_BODY); table.setRowHeight(32); table.setShowGrid(false);
            table.setBackground(BG_CARD); table.setForeground(TEXT_PRIMARY);
            table.setSelectionBackground(new Color(0xEEF2FF)); table.setSelectionForeground(TEXT_PRIMARY);
            table.getTableHeader().setFont(FONT_LABEL); table.getTableHeader().setBackground(BG_PAGE);

            int[] widths = { 45, 55, 100, 160, 160, 130, 60, 110 };
            for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

            DefaultTableCellRenderer centerR = new DefaultTableCellRenderer();
            centerR.setHorizontalAlignment(SwingConstants.CENTER);
            table.getColumnModel().getColumn(0).setCellRenderer(centerR);
            table.getColumnModel().getColumn(1).setCellRenderer(centerR);
            table.getColumnModel().getColumn(7).setCellRenderer(new NumberCellRenderer());
            table.setDefaultRenderer(Object.class, new AlternatingRowRenderer());
            table.getColumnModel().getColumn(6).setCellRenderer(new SexBadgeRenderer());

            JScrollPane sp = new JScrollPane(table);
            sp.setBorder(new MatteBorder(1, 0, 0, 0, BORDER_COLOR));
            sp.getViewport().setBackground(BG_CARD);
            card.add(sp, BorderLayout.CENTER);

            add(card, BorderLayout.CENTER);
            setupButtonActions(btnAdd, btnDelete, btnExcel);
        }

        private JButton createActionButton(String text, Color bg, Color fg) {
            JButton b = new JButton(text);
            b.setBackground(bg); b.setForeground(fg);
            b.setFont(new Font(SYS_FONT, Font.BOLD, 12));
            b.setOpaque(true); b.setBorderPainted(false);
            b.setFocusPainted(false); b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            return b;
        }

        private void setupButtonActions(JButton btnAdd, JButton btnDelete, JButton btnExcel) {
            btnAdd.addActionListener(e -> {
                JTextField txtYear     = new JTextField("2567");
                JTextField txtProvince = new JTextField("นนทบุรี");
                JTextField txtDistrict = new JTextField("อำเภอเมืองนนทบุรี");
                JTextField txtArea     = new JTextField("ในเขตปกครอง");
                JTextField txtAge      = new JTextField("อายุ 20 ปี");
                JComboBox<String> cbSex = new JComboBox<>(new String[]{"ชาย", "หญิง"});
                JTextField txtCount    = new JTextField("100");

                Object[] message = {
                    "ปี (พ.ศ.):", txtYear, "จังหวัด:", txtProvince, "อำเภอ:", txtDistrict,
                    "พื้นที่:", txtArea, "ช่วงอายุ:", txtAge, "เพศ:", cbSex, "จำนวน (คน):", txtCount
                };

                int option = JOptionPane.showConfirmDialog(this, message, "เพิ่มข้อมูลประชากรใหม่", JOptionPane.OK_CANCEL_OPTION);
                if (option == JOptionPane.OK_OPTION) {
                    try {
                        Integer.parseInt(txtCount.getText().trim());
                        String[] newRow = {
                            txtYear.getText().trim(), txtProvince.getText().trim(), "-",
                            txtArea.getText().trim(), txtDistrict.getText().trim(),
                            txtAge.getText().trim(), cbSex.getSelectedItem().toString(),
                            txtCount.getText().trim()
                        };
                        dashboard.addRowData(newRow);
                        JOptionPane.showMessageDialog(this, "เพิ่มข้อมูลสำเร็จ!", "สำเร็จ", JOptionPane.INFORMATION_MESSAGE);
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(this, "กรุณากรอกจำนวนให้เป็นตัวเลข!", "เกิดข้อผิดพลาด", JOptionPane.ERROR_MESSAGE);
                    }
                }
            });

            btnDelete.addActionListener(e -> {
                int selectedRow = table.getSelectedRow();
                if (selectedRow == -1) {
                    JOptionPane.showMessageDialog(this, "กรุณาคลิกเลือกแถวในตารางที่ต้องการลบก่อน", "แจ้งเตือน", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                int confirm = JOptionPane.showConfirmDialog(this, "คุณต้องการลบข้อมูลที่เลือกใช่หรือไม่?", "ยืนยันการลบ", JOptionPane.YES_NO_OPTION);
                if (confirm == JOptionPane.YES_OPTION) {
                    String[] rowToRemove = currentRows.get(selectedRow);
                    dashboard.removeRowData(rowToRemove);
                }
            });

            btnExcel.addActionListener(e -> {
                if (currentRows.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "ไม่มีข้อมูลให้ส่งออก", "แจ้งเตือน", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                JFileChooser fileChooser = new JFileChooser();
                fileChooser.setDialogTitle("เลือกที่บันทึกไฟล์ Excel (CSV)");
                fileChooser.setSelectedFile(new File("Nonthaburi_Population.csv"));
                int userSelection = fileChooser.showSaveDialog(this);
                if (userSelection == JFileChooser.APPROVE_OPTION) {
                    File fileToSave = fileChooser.getSelectedFile();
                    if (!fileToSave.getName().toLowerCase().endsWith(".csv")) {
                        fileToSave = new File(fileToSave.getParentFile(), fileToSave.getName() + ".csv");
                    }
                    exportToCSV(fileToSave);
                }
            });
        }

        private void exportToCSV(File file) {
            try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
                pw.write('\ufeff');
                pw.println("ปี,จังหวัด,เขตปกครอง,พื้นที่,อำเภอ,อายุ,เพศ,จำนวน");
                for (String[] r : currentRows) {
                    String[] rowExport = r.clone();
                    rowExport[1] = "นนทบุรี";
                    pw.println(String.join(",", rowExport));
                }
                JOptionPane.showMessageDialog(this, "บันทึกไฟล์สำเร็จ:\n" + file.getAbsolutePath(), "Success", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "เกิดข้อผิดพลาดในการบันทึกไฟล์:\n" + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }

        void update(List<String[]> rows) {
            currentRows = rows;
            tableModel.setRowCount(0);
            int limit = currentLimit == -1 ? rows.size() : Math.min(rows.size(), currentLimit);
            for (int i = 0; i < limit; i++) {
                String[] r = rows.get(i);
                tableModel.addRow(new Object[]{
                    i + 1, r[COL_YEAR].trim(), r[COL_PROVINCE].trim(), r[COL_DISTRICT].trim(),
                    r[COL_AREA].trim(), r[COL_AGE].trim(), r[COL_SEX].trim(), r[COL_COUNT].trim()
                });
            }
            countLabel.setText(String.format("แสดง %,d จาก %,d รายการ", limit, rows.size()));
        }
    }

    // ── Cell Renderers ─────────────────────────────────────────────
    static class AlternatingRowRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, foc, row, col);
            setBorder(new EmptyBorder(0, 12, 0, 12));
            if (!sel) setBackground(row % 2 == 0 ? BG_CARD : new Color(0xFAFBFF));
            return this;
        }
    }
    static class NumberCellRenderer extends DefaultTableCellRenderer {
        NumberCellRenderer() { setHorizontalAlignment(RIGHT); }
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
            try { long n = Long.parseLong(v.toString().trim()); v = String.format("%,d", n); } catch (Exception ignored) {}
            super.getTableCellRendererComponent(t, v, sel, foc, row, col);
            setBorder(new EmptyBorder(0, 12, 0, 12));
            if (!sel) setBackground(row % 2 == 0 ? BG_CARD : new Color(0xFAFBFF));
            return this;
        }
    }
    static class SexBadgeRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, foc, row, col);
            String sex = v == null ? "" : v.toString();
            if (sex.equals("ชาย")) setForeground(MALE_COLOR);
            else if (sex.equals("หญิง")) setForeground(FEMALE_COLOR);
            else setForeground(TEXT_PRIMARY);
            setBorder(new EmptyBorder(0, 12, 0, 12));
            if (!sel) setBackground(row % 2 == 0 ? BG_CARD : new Color(0xFAFBFF));
            return this;
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  BarChartPanel & PieChartPanel
    // ══════════════════════════════════════════════════════════════
    static class BarChartPanel extends JPanel {
        private Map<String, long[]> districtData = new LinkedHashMap<>();
        BarChartPanel() { setOpaque(false); }
        void update(List<String[]> rows) {
            Map<String, long[]> tmp = new LinkedHashMap<>();
            for (String[] r : rows) {
                String d = r[COL_DISTRICT].trim(); long cnt = parseLong(r[COL_COUNT]);
                tmp.computeIfAbsent(d, k -> new long[2]);
                if (r[COL_SEX].trim().equals("ชาย")) tmp.get(d)[0] += cnt; else tmp.get(d)[1] += cnt;
            }
            districtData = tmp.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue()[0]+b.getValue()[1], a.getValue()[0]+a.getValue()[1]))
                .limit(7)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a,b)->a, LinkedHashMap::new));
            repaint();
        }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g); Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(BG_CARD); g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            int W = getWidth(), H = getHeight(); int padL=70, padR=20, padT=50, padB=60;
            int chartW = W-padL-padR, chartH = H-padT-padB;
            g2.setFont(FONT_LABEL); g2.setColor(TEXT_PRIMARY); g2.drawString("ประชากรแยกตามอำเภอ", padL, 28);
            int lx = W-130; g2.setColor(MALE_COLOR); g2.fillRoundRect(lx,16,12,12,4,4);
            g2.setFont(FONT_SMALL); g2.setColor(TEXT_SECONDARY); g2.drawString("ชาย", lx+16, 26);
            g2.setColor(FEMALE_COLOR); g2.fillRoundRect(lx+50,16,12,12,4,4); g2.drawString("หญิง", lx+66, 26);
            if (districtData.isEmpty()) { g2.drawString("ไม่มีข้อมูล", W/2-30, H/2); g2.dispose(); return; }
            long maxVal = districtData.values().stream().mapToLong(v->v[0]+v[1]).max().orElse(1);
            int gridLines = 5; g2.setFont(FONT_SMALL);
            for (int i=0; i<=gridLines; i++) {
                int y = padT + chartH - (int)((double)i/gridLines*chartH);
                g2.setColor(BORDER_COLOR); g2.drawLine(padL, y, padL+chartW, y);
                g2.setColor(TEXT_SECONDARY); g2.drawString(formatK((long)((double)i/gridLines*maxVal)), 4, y+4);
            }
            int n=districtData.size(), groupW=chartW/n, barW=Math.max(8,groupW/3), gap=4, gi=0;
            for (Map.Entry<String, long[]> e : districtData.entrySet()) {
                int cx = padL + gi*groupW + groupW/2;
                long male=e.getValue()[0], female=e.getValue()[1];
                int maleH=(int)((double)male/maxVal*chartH); g2.setColor(MALE_COLOR); g2.fillRoundRect(cx-barW-gap,padT+chartH-maleH,barW,maleH,4,4);
                int femaleH=(int)((double)female/maxVal*chartH); g2.setColor(FEMALE_COLOR); g2.fillRoundRect(cx+gap,padT+chartH-femaleH,barW,femaleH,4,4);
                String label=e.getKey().replace("อำเภอ","").replace("เขต","").trim();
                g2.setFont(new Font(SYS_FONT,Font.PLAIN,10)); g2.setColor(TEXT_SECONDARY);
                g2.drawString(label, cx-g2.getFontMetrics().stringWidth(label)/2, padT+chartH+16); gi++;
            }
            g2.dispose();
        }
        private String formatK(long v) { if(v>=1_000_000) return String.format("%.1fM",v/1_000_000.0); if(v>=1_000) return String.format("%.0fK",v/1_000.0); return String.valueOf(v); }
        private long parseLong(String s) { try { return Long.parseLong(s.trim()); } catch (Exception e) { return 0; } }
    }

    static class PieChartPanel extends JPanel {
        private long male=0, female=0;
        PieChartPanel() { setOpaque(false); }
        void update(List<String[]> rows) {
            male   = rows.stream().filter(r->r[COL_SEX].trim().equals("ชาย"))  .mapToLong(r->parseLong(r[COL_COUNT])).sum();
            female = rows.stream().filter(r->r[COL_SEX].trim().equals("หญิง")).mapToLong(r->parseLong(r[COL_COUNT])).sum();
            repaint();
        }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g); Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(BG_CARD); g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            int W=getWidth(), H=getHeight();
            g2.setFont(FONT_LABEL); g2.setColor(TEXT_PRIMARY); g2.drawString("สัดส่วนเพศ", 20, 28);
            long total = male+female;
            if (total==0) { g2.setFont(FONT_BODY); g2.setColor(TEXT_SECONDARY); g2.drawString("ไม่มีข้อมูล",W/2-30,H/2); g2.dispose(); return; }
            int size=Math.min(W/2,H-80), px=(W/2-size)/2+10, py=(H-size)/2+10;
            double maleAngle=360.0*male/total;
            g2.setColor(MALE_COLOR);   g2.fillArc(px,py,size,size,90,-(int)maleAngle);
            g2.setColor(FEMALE_COLOR); g2.fillArc(px,py,size,size,90-(int)maleAngle,-(int)(360-maleAngle));
            g2.setColor(BG_CARD); int hole=size/3; g2.fillOval(px+(size-hole)/2, py+(size-hole)/2, hole, hole);
            g2.setFont(FONT_SMALL); g2.setColor(TEXT_SECONDARY); String cText="รวม";
            g2.drawString(cText, px+(size-g2.getFontMetrics().stringWidth(cText))/2, py+size/2-4);
            g2.setFont(new Font(SYS_FONT,Font.BOLD,13)); g2.setColor(TEXT_PRIMARY); String totStr=formatK(total);
            g2.drawString(totStr, px+(size-g2.getFontMetrics().stringWidth(totStr))/2, py+size/2+14);
            int lx=W/2+10, ly=H/2-40;
            drawLegendItem(g2,lx,ly,MALE_COLOR,"ชาย",male,total);
            drawLegendItem(g2,lx,ly+60,FEMALE_COLOR,"หญิง",female,total);
            g2.dispose();
        }
        private void drawLegendItem(Graphics2D g2,int x,int y,Color color,String label,long val,long total) {
            g2.setColor(color); g2.fillRoundRect(x,y,14,14,4,4);
            g2.setFont(FONT_LABEL); g2.setColor(TEXT_PRIMARY); g2.drawString(label,x+20,y+12);
            g2.setFont(FONT_NUM);   g2.setColor(color);        g2.drawString(formatK(val),x,y+42);
            g2.setFont(FONT_SMALL); g2.setColor(TEXT_SECONDARY);
            g2.drawString(String.format("%.1f%%",total>0?100.0*val/total:0),x,y+56);
        }
        private String formatK(long v) { if(v>=1_000_000) return String.format("%.2fM",v/1_000_000.0); if(v>=1_000) return String.format("%.1fK",v/1_000.0); return String.valueOf(v); }
        private long parseLong(String s) { try { return Long.parseLong(s.trim()); } catch (Exception e) { return 0; } }
    }

    static JPanel createCard() {
        JPanel p = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2=(Graphics2D)g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(BG_CARD); g2.fillRoundRect(0,0,getWidth(),getHeight(),12,12); g2.dispose();
                super.paintComponent(g);
            }
        };
        p.setOpaque(false); p.setBorder(new EmptyBorder(14,16,14,16)); return p;
    }
}
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.sql.*;

/*
 * NFL Franchise Explorer: Java Swing + JDBC + PostgreSQL.
 * Main tables used (see Create_Table_project.sql):
 * Team_Players(pid, fname, lname, positions, jersey_number, regular_practice_squad, health_status, ...)
 * Coaches(cid, fname, lname, position, defensive_offensive, salary, mid, reports_to_cid, ...)
 * Opposing_Players(opid, fname, lname, team, positions, ...)
 * Games(gid, date_of_game, home_team, away_team)
 * Managers(mid, fname, lname, rank, salary, ...)
 * plus Who_Coaches, Team_Plays, Inspects, Practices_In, Analyze_Opposing, Offensive_Stats_Home
 */
public class NFLExplorer {
    // from template leave in ?
    /*
    private static final String URL = "jdbc:postgresql://localhost:5432/nfl";
    private static final String USER = "postgres";
    private static final String PASSWORD = "";
    */

    private Connection db;
    private JFrame frame;
    private JLabel status;
    private JTable playerTable, coachTable, opposingTable, gameTable, managerTable;
    private JTextField playerSearch, coachSearch, opposingSearch, gameSearch, managerSearch;

 
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new NFLExplorer().start());
    }

    private void start() {
        try {
            db = DriverManager.getConnection(URL, USER, PASSWORD);
            frame = new JFrame("NFL Franchise Explorer");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(1100, 620);
            frame.setLocationRelativeTo(null);
            frame.setLayout(new BorderLayout(8, 8));

            JLabel title = new JLabel("NFL Franchise Explorer");
            title.setFont(new Font("SansSerif", Font.BOLD, 24));
            title.setBorder(BorderFactory.createEmptyBorder(12, 14, 4, 14));
            frame.add(title, BorderLayout.NORTH);

            JTabbedPane tabs = new JTabbedPane();
            tabs.addTab("Players", playersTab());
            tabs.addTab("Coaches", coachesTab());
            tabs.addTab("Opposing Players", opposingTab());
            tabs.addTab("Games", gamesTab());
            tabs.addTab("Managers", managersTab());
            tabs.addTab("Reports", reportsTab());
            frame.add(tabs, BorderLayout.CENTER);

            status = new JLabel("Connected to " + URL);
            status.setBorder(BorderFactory.createEmptyBorder(4, 14, 10, 14));
            frame.add(status, BorderLayout.SOUTH);
            frame.setVisible(true);

            searchPlayers(); searchCoaches(); searchOpposing(); searchGames(); searchManagers();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null,
                "Could not connect to PostgreSQL:\n" + e.getMessage()
                + "\n\nCheck the connection settings at the top of NFLExplorer.java.",
                "Connection error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    private JPanel playersTab() {
        JPanel p = basePanel();
        playerSearch = new JTextField();
        JButton find = new JButton("Search");
        playerTable = table();
        find.addActionListener(e -> searchPlayers());
        playerSearch.addActionListener(e -> searchPlayers());

        JButton add = new JButton("Add player");
        JButton edit = new JButton("Edit player");
        JButton delete = new JButton("Delete player");
        JButton details = new JButton("Show player details");
        add.addActionListener(e -> playerForm(null));
        edit.addActionListener(e -> { Integer id = selectedId(playerTable, "player"); if (id != null) playerForm(id); });
        delete.addActionListener(e -> {
            Integer id = selectedId(playerTable, "player");
            if (id != null && confirm("Delete player #" + id + "?")
                && update("Player deleted.", "DELETE FROM Team_Players WHERE pid = ?", id)) searchPlayers();
        });
        details.addActionListener(e -> { Integer id = selectedId(playerTable, "player"); if (id != null) playerDetails(id); });

        p.add(searchBar("Player name:", playerSearch, find), BorderLayout.NORTH);
        p.add(new JScrollPane(playerTable), BorderLayout.CENTER);
        p.add(buttons(add, edit, delete, details), BorderLayout.SOUTH);
        return p;
    }

    private void searchPlayers() {
        query(playerTable,
            "SELECT pid, fname, lname, positions, jersey_number, regular_practice_squad, health_status, salary " +
            "FROM Team_Players WHERE LOWER(fname || ' ' || lname) LIKE LOWER(?) ORDER BY lname, fname LIMIT 200",
            "%" + playerSearch.getText().trim() + "%",
            "ID", "First name", "Last name", "Positions", "Jersey", "Squad", "Health", "Salary");
    }
//if input invalid reopens form
    private void playerForm(Integer id) {
        String[] labels = {"Player ID *", "First name *", "Last name *", "Positions * (e.g. WR, KR)",
            "Jersey # (0-99)", "Squad * (Regular / Practice Squad)", "Health status *", "Age", "Height (in)",
            "Weight (lb)", "Salary", "Years experience", "Hire date (YYYY-MM-DD)", "Manager ID *", "Mentor player ID"};
        String[] values = (id == null)
            ? new String[]{"", "", "", "", "", "Regular", "Healthy", "", "", "", "", "", "", "", ""}
            : loadRow("SELECT pid, fname, lname, positions, jersey_number, regular_practice_squad, health_status, " +
                      "age, height, weight, salary, experience, hire_date, mid, mentor_pid FROM Team_Players WHERE pid = ?",
                      id, labels.length);
        if (values == null) return;
        while (true) {
            String[] v = form(id == null ? "Add player" : "Edit player #" + id, labels, values, id != null);
            if (v == null) return;
            try {
                Object[] p = {
                    val(v[0], "int", "Player ID", true), val(v[1], "text", "First name", true),
                    val(v[2], "text", "Last name", true), val(v[3], "text", "Positions", true),
                    val(v[4], "int", "Jersey #", false), val(v[5], "text", "Squad", true),
                    val(v[6], "text", "Health status", true), val(v[7], "int", "Age", false),
                    val(v[8], "num", "Height", false), val(v[9], "num", "Weight", false),
                    val(v[10], "num", "Salary", false), val(v[11], "int", "Years experience", false),
                    val(v[12], "date", "Hire date", false), val(v[13], "int", "Manager ID", true),
                    val(v[14], "int", "Mentor player ID", false)};
                boolean ok = (id == null)
                    ? update("Player added.",
                        "INSERT INTO Team_Players (pid, fname, lname, positions, jersey_number, regular_practice_squad, " +
                        "health_status, age, height, weight, salary, experience, hire_date, mid, mentor_pid) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", p)
                    : update("Player updated.",
                        "UPDATE Team_Players SET fname = ?, lname = ?, positions = ?, jersey_number = ?, " +
                        "regular_practice_squad = ?, health_status = ?, age = ?, height = ?, weight = ?, salary = ?, " +
                        "experience = ?, hire_date = ?, mid = ?, mentor_pid = ? WHERE pid = ?", keyLast(p));
                if (ok) searchPlayers();
                return;
            } catch (IllegalArgumentException ex) { error(ex.getMessage()); values = v; }
        }
    }


    private void playerDetails(int pid) {
        String sql = "SELECT fname, lname, positions, jersey_number, regular_practice_squad, health_status " +
                     "FROM Team_Players WHERE pid = ?";
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setInt(1, pid);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) { message("Player not found."); return; }
                StringBuilder s = new StringBuilder(rs.getString("fname") + " " + rs.getString("lname")
                    + "  #" + rs.getString("jersey_number") + "  (" + rs.getString("positions") + ")\n"
                    + rs.getString("regular_practice_squad") + " | " + rs.getString("health_status") + "\n\n");
                s.append("MANAGER\n").append(listFor(
                    "SELECT m.fname || ' ' || m.lname FROM Team_Players p JOIN Managers m ON m.mid = p.mid " +
                    "WHERE p.pid = ?", pid));
                s.append("\nMENTOR\n").append(listFor(
                    "SELECT m.fname || ' ' || m.lname FROM Team_Players p JOIN Team_Players m ON m.pid = p.mentor_pid " +
                    "WHERE p.pid = ?", pid));
                s.append("\nCOACHES\n").append(listFor(
                    "SELECT DISTINCT c.fname || ' ' || c.lname || ' (' || c.position || ')' " +
                    "FROM Who_Coaches w JOIN Coaches c ON c.cid = w.cid WHERE w.pid = ? ORDER BY 1", pid));
                s.append("\nGAMES PLAYED\n").append(listFor(
                    "SELECT g.date_of_game || '  ' || g.home_team || ' vs ' || g.away_team " +
                    "FROM Team_Plays tp JOIN Games g ON g.gid = tp.gid WHERE tp.pid = ? ORDER BY g.date_of_game", pid));
                s.append("\nMEDICAL\n").append(listFor(
                    "SELECT i.date || '  ' || COALESCE(i.diagnosis, '') || '  (Dr. ' || d.lname || ')' " +
                    "FROM Inspects i JOIN Team_Doctors d ON d.did = i.did WHERE i.pid = ? ORDER BY i.date DESC", pid));
                JTextArea area = new JTextArea(s.toString(), 22, 60);
                area.setEditable(false);
                area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
                JOptionPane.showMessageDialog(frame, new JScrollPane(area),
                    "Player details", JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (SQLException e) { sqlError(e); }
    }

    private JPanel coachesTab() {
        JPanel p = basePanel();
        coachSearch = new JTextField();
        JButton find = new JButton("Search");
        coachTable = table();
        find.addActionListener(e -> searchCoaches());
        coachSearch.addActionListener(e -> searchCoaches());

        JButton add = new JButton("Add coach");
        JButton edit = new JButton("Edit coach");
        JButton delete = new JButton("Delete coach");
        JButton related = new JButton("Show players coached");
        add.addActionListener(e -> coachForm(null));
        edit.addActionListener(e -> { Integer id = selectedId(coachTable, "coach"); if (id != null) coachForm(id); });
        delete.addActionListener(e -> {
            Integer id = selectedId(coachTable, "coach");
            if (id != null && confirm("Delete coach #" + id + "?")
                && update("Coach deleted.", "DELETE FROM Coaches WHERE cid = ?", id)) searchCoaches();
        });
        related.addActionListener(e -> {
            Integer id = selectedId(coachTable, "coach");
            if (id != null) showRelated("Players coached by coach #" + id,
                "SELECT DISTINCT p.fname || ' ' || p.lname, p.positions FROM Who_Coaches w " +
                "JOIN Team_Players p ON p.pid = w.pid WHERE w.cid = ? ORDER BY 1", id, "Player", "Positions");
        });

        p.add(searchBar("Coach name or position:", coachSearch, find), BorderLayout.NORTH);
        p.add(new JScrollPane(coachTable), BorderLayout.CENTER);
        p.add(buttons(add, edit, delete, related), BorderLayout.SOUTH);
        return p;
    }

    private void searchCoaches() {
        query(coachTable,
            "SELECT cid, fname, lname, position, defensive_offensive, salary, reports_to_cid FROM Coaches " +
            "WHERE LOWER(fname || ' ' || lname || ' ' || position) LIKE LOWER(?) ORDER BY lname, fname LIMIT 200",
            "%" + coachSearch.getText().trim() + "%",
            "ID", "First name", "Last name", "Position", "Side", "Salary", "Reports to");
    }

    private void coachForm(Integer id) {
        String[] labels = {"Coach ID *", "First name *", "Last name *", "Position *",
            "Side (Offensive/Defensive/Special Teams/Both)", "Salary", "Age", "Gender",
            "Hire date (YYYY-MM-DD)", "Years experience", "Manager ID *", "Reports to coach ID"};
        String[] values = (id == null) ? blank(labels.length)
            : loadRow("SELECT cid, fname, lname, position, defensive_offensive, salary, age, gender, hire_date, " +
                      "experience, mid, reports_to_cid FROM Coaches WHERE cid = ?", id, labels.length);
        if (values == null) return;
        while (true) {
            String[] v = form(id == null ? "Add coach" : "Edit coach #" + id, labels, values, id != null);
            if (v == null) return;
            try {
                Object[] p = {
                    val(v[0], "int", "Coach ID", true), val(v[1], "text", "First name", true),
                    val(v[2], "text", "Last name", true), val(v[3], "text", "Position", true),
                    val(v[4], "text", "Side", false), val(v[5], "num", "Salary", false),
                    val(v[6], "int", "Age", false), val(v[7], "text", "Gender", false),
                    val(v[8], "date", "Hire date", false), val(v[9], "int", "Years experience", false),
                    val(v[10], "int", "Manager ID", true), val(v[11], "int", "Reports to coach ID", false)};
                boolean ok = (id == null)
                    ? update("Coach added.",
                        "INSERT INTO Coaches (cid, fname, lname, position, defensive_offensive, salary, age, gender, " +
                        "hire_date, experience, mid, reports_to_cid) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", p)
                    : update("Coach updated.",
                        "UPDATE Coaches SET fname = ?, lname = ?, position = ?, defensive_offensive = ?, salary = ?, " +
                        "age = ?, gender = ?, hire_date = ?, experience = ?, mid = ?, reports_to_cid = ? WHERE cid = ?",
                        keyLast(p));
                if (ok) searchCoaches();
                return;
            } catch (IllegalArgumentException ex) { error(ex.getMessage()); values = v; }
        }
    }

    private JPanel opposingTab() {
        JPanel p = basePanel();
        opposingSearch = new JTextField();
        JButton find = new JButton("Search");
        opposingTable = table();
        find.addActionListener(e -> searchOpposing());
        opposingSearch.addActionListener(e -> searchOpposing());

        JButton add = new JButton("Add opposing player");
        JButton edit = new JButton("Edit opposing player");
        JButton delete = new JButton("Delete opposing player");
        JButton related = new JButton("Show scouting reports");
        add.addActionListener(e -> opposingForm(null));
        edit.addActionListener(e -> { Integer id = selectedId(opposingTable, "player"); if (id != null) opposingForm(id); });
        delete.addActionListener(e -> {
            Integer id = selectedId(opposingTable, "player");
            if (id != null && confirm("Delete opposing player #" + id + "?")
                && update("Opposing player deleted.", "DELETE FROM Opposing_Players WHERE opid = ?", id)) searchOpposing();
        });
        related.addActionListener(e -> {
            Integer id = selectedId(opposingTable, "player");
            if (id != null) showRelated("Scouting reports for opposing player #" + id,
                "SELECT a.date, s.fname || ' ' || s.lname, a.analysis FROM Analyze_Opposing a " +
                "JOIN Statistical_Team s ON s.stid = a.stid WHERE a.opid = ? ORDER BY a.date DESC",
                id, "Date", "Analyst", "Analysis");
        });

        p.add(searchBar("Name or team:", opposingSearch, find), BorderLayout.NORTH);
        p.add(new JScrollPane(opposingTable), BorderLayout.CENTER);
        p.add(buttons(add, edit, delete, related), BorderLayout.SOUTH);
        return p;
    }

    private void searchOpposing() {
        query(opposingTable,
            "SELECT opid, fname, lname, team, positions, age, experience FROM Opposing_Players " +
            "WHERE LOWER(fname || ' ' || lname || ' ' || team) LIKE LOWER(?) ORDER BY team, lname LIMIT 200",
            "%" + opposingSearch.getText().trim() + "%",
            "ID", "First name", "Last name", "Team", "Positions", "Age", "Experience");
    }

    private void opposingForm(Integer id) {
        String[] labels = {"Opposing player ID *", "First name *", "Last name *", "Team *", "Positions *",
            "Age", "Height (in)", "Weight (lb)", "Years experience"};
        String[] values = (id == null) ? blank(labels.length)
            : loadRow("SELECT opid, fname, lname, team, positions, age, height, weight, experience " +
                      "FROM Opposing_Players WHERE opid = ?", id, labels.length);
        if (values == null) return;
        while (true) {
            String[] v = form(id == null ? "Add opposing player" : "Edit opposing player #" + id, labels, values, id != null);
            if (v == null) return;
            try {
                Object[] p = {
                    val(v[0], "int", "Opposing player ID", true), val(v[1], "text", "First name", true),
                    val(v[2], "text", "Last name", true), val(v[3], "text", "Team", true),
                    val(v[4], "text", "Positions", true), val(v[5], "int", "Age", false),
                    val(v[6], "num", "Height", false), val(v[7], "num", "Weight", false),
                    val(v[8], "int", "Years experience", false)};
                boolean ok = (id == null)
                    ? update("Opposing player added.",
                        "INSERT INTO Opposing_Players (opid, fname, lname, team, positions, age, height, weight, experience) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)", p)
                    : update("Opposing player updated.",
                        "UPDATE Opposing_Players SET fname = ?, lname = ?, team = ?, positions = ?, age = ?, " +
                        "height = ?, weight = ?, experience = ? WHERE opid = ?", keyLast(p));
                if (ok) searchOpposing();
                return;
            } catch (IllegalArgumentException ex) { error(ex.getMessage()); values = v; }
        }
    }
    private JPanel gamesTab() {
        JPanel p = basePanel();
        gameSearch = new JTextField();
        JButton find = new JButton("Search");
        gameTable = table();
        find.addActionListener(e -> searchGames());
        gameSearch.addActionListener(e -> searchGames());

        JButton add = new JButton("Add game");
        JButton edit = new JButton("Edit game");
        JButton delete = new JButton("Delete game");
        JButton related = new JButton("Show our players in game");
        add.addActionListener(e -> gameForm(null));
        edit.addActionListener(e -> { Integer id = selectedId(gameTable, "game"); if (id != null) gameForm(id); });
        delete.addActionListener(e -> {
            Integer id = selectedId(gameTable, "game");
            if (id != null && confirm("Delete game #" + id + "?")
                && update("Game deleted.", "DELETE FROM Games WHERE gid = ?", id)) searchGames();
        });
        related.addActionListener(e -> {
            Integer id = selectedId(gameTable, "game");
            if (id != null) showRelated("Players in game #" + id,
                "SELECT p.fname || ' ' || p.lname, p.positions FROM Team_Plays tp " +
                "JOIN Team_Players p ON p.pid = tp.pid WHERE tp.gid = ? ORDER BY 1", id, "Player", "Positions");
        });

        p.add(searchBar("Team:", gameSearch, find), BorderLayout.NORTH);
        p.add(new JScrollPane(gameTable), BorderLayout.CENTER);
        p.add(buttons(add, edit, delete, related), BorderLayout.SOUTH);
        return p;
    }

    private void searchGames() {
        query(gameTable,
            "SELECT gid, date_of_game, home_team, away_team FROM Games " +
            "WHERE LOWER(home_team || ' ' || away_team) LIKE LOWER(?) ORDER BY date_of_game DESC LIMIT 200",
            "%" + gameSearch.getText().trim() + "%", "ID", "Date", "Home team", "Away team");
    }

    private void gameForm(Integer id) {
        String[] labels = {"Game ID *", "Date * (YYYY-MM-DD)", "Home team *", "Away team *"};
        String[] values = (id == null) ? blank(labels.length)
            : loadRow("SELECT gid, date_of_game, home_team, away_team FROM Games WHERE gid = ?", id, labels.length);
        if (values == null) return;
        while (true) {
            String[] v = form(id == null ? "Add game" : "Edit game #" + id, labels, values, id != null);
            if (v == null) return;
            try {
                Object[] p = {
                    val(v[0], "int", "Game ID", true), val(v[1], "date", "Date", true),
                    val(v[2], "text", "Home team", true), val(v[3], "text", "Away team", true)};
                if (v[2].equalsIgnoreCase(v[3])) throw new IllegalArgumentException("Home and away team must be different.");
                boolean ok = (id == null)
                    ? update("Game added.", "INSERT INTO Games (gid, date_of_game, home_team, away_team) VALUES (?, ?, ?, ?)", p)
                    : update("Game updated.", "UPDATE Games SET date_of_game = ?, home_team = ?, away_team = ? WHERE gid = ?",
                        keyLast(p));
                if (ok) searchGames();
                return;
            } catch (IllegalArgumentException ex) { error(ex.getMessage()); values = v; }
        }
    }

    private JPanel managersTab() {
        JPanel p = basePanel();
        managerSearch = new JTextField();
        JButton find = new JButton("Search");
        managerTable = table();
        find.addActionListener(e -> searchManagers());
        managerSearch.addActionListener(e -> searchManagers());

        JButton add = new JButton("Add manager");
        JButton edit = new JButton("Edit manager");
        JButton delete = new JButton("Delete manager");
        JButton related = new JButton("Show players managed");
        add.addActionListener(e -> managerForm(null));
        edit.addActionListener(e -> { Integer id = selectedId(managerTable, "manager"); if (id != null) managerForm(id); });
        delete.addActionListener(e -> {
            Integer id = selectedId(managerTable, "manager");
            if (id != null && confirm("Delete manager #" + id + "?")
                && update("Manager deleted.", "DELETE FROM Managers WHERE mid = ?", id)) searchManagers();
        });
        related.addActionListener(e -> {
            Integer id = selectedId(managerTable, "manager");
            if (id != null) showRelated("Players managed by manager #" + id,
                "SELECT fname || ' ' || lname, positions, regular_practice_squad FROM Team_Players " +
                "WHERE mid = ? ORDER BY lname", id, "Player", "Positions", "Squad");
        });

        p.add(searchBar("Manager name:", managerSearch, find), BorderLayout.NORTH);
        p.add(new JScrollPane(managerTable), BorderLayout.CENTER);
        p.add(buttons(add, edit, delete, related), BorderLayout.SOUTH);
        return p;
    }

    private void searchManagers() {
        query(managerTable,
            "SELECT mid, fname, lname, rank, salary, experience FROM Managers " +
            "WHERE LOWER(fname || ' ' || lname) LIKE LOWER(?) ORDER BY lname, fname LIMIT 200",
            "%" + managerSearch.getText().trim() + "%", "ID", "First name", "Last name", "Rank", "Salary", "Experience");
    }

    private void managerForm(Integer id) {
        String[] labels = {"Manager ID *", "First name *", "Last name *", "Rank / title", "Age", "Salary",
            "Hire date (YYYY-MM-DD)", "Years experience"};
        String[] values = (id == null) ? blank(labels.length)
            : loadRow("SELECT mid, fname, lname, rank, age, salary, hire_date, experience FROM Managers WHERE mid = ?",
                      id, labels.length);
        if (values == null) return;
        while (true) {
            String[] v = form(id == null ? "Add manager" : "Edit manager #" + id, labels, values, id != null);
            if (v == null) return;
            try {
                Object[] p = {
                    val(v[0], "int", "Manager ID", true), val(v[1], "text", "First name", true),
                    val(v[2], "text", "Last name", true), val(v[3], "text", "Rank", false),
                    val(v[4], "int", "Age", false), val(v[5], "num", "Salary", false),
                    val(v[6], "date", "Hire date", false), val(v[7], "int", "Years experience", false)};
                boolean ok = (id == null)
                    ? update("Manager added.",
                        "INSERT INTO Managers (mid, fname, lname, rank, age, salary, hire_date, experience) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", p)
                    : update("Manager updated.",
                        "UPDATE Managers SET fname = ?, lname = ?, rank = ?, age = ?, salary = ?, hire_date = ?, " +
                        "experience = ? WHERE mid = ?", keyLast(p));
                if (ok) searchManagers();
                return;
            } catch (IllegalArgumentException ex) { error(ex.getMessage()); values = v; }
        }
    }


    private JPanel reportsTab() {
        JPanel p = basePanel();
        JComboBox<String> choice = new JComboBox<>();
        for (String[] r : REPORTS) choice.addItem(r[0]);
        JButton run = new JButton("Run report");
        JTable results = table();
        JLabel info = new JLabel(" ");

        run.addActionListener(e -> {
            String[] report = REPORTS[choice.getSelectedIndex()];
            String param = null;
            if (report[2] != null) {
                param = JOptionPane.showInputDialog(frame, report[2]);
                if (param == null) return;   
                param = "%" + param.trim() + "%";
            }
            long start = System.currentTimeMillis();
            int rows = runReport(results, report[1], param);
            if (rows >= 0) {
                info.setText(rows + " row(s) in " + (System.currentTimeMillis() - start) + " ms");
                success("Report finished.");
            }
        });

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.add(new JLabel("Report:"), BorderLayout.WEST);
        top.add(choice, BorderLayout.CENTER);
        top.add(run, BorderLayout.EAST);
        p.add(top, BorderLayout.NORTH);
        p.add(new JScrollPane(results), BorderLayout.CENTER);
        p.add(info, BorderLayout.SOUTH);
        return p;
    }

    // given from example
    private JPanel basePanel() {
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        return p;
    }

    private JPanel searchBar(String label, JTextField field, JButton button) {
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.add(new JLabel(label), BorderLayout.WEST);
        p.add(field, BorderLayout.CENTER);
        p.add(button, BorderLayout.EAST);
        return p;
    }

    private JPanel buttons(JButton... list) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JButton b : list) p.add(b);
        return p;
    }

    private JTable table() {
        JTable t = new JTable();
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setAutoCreateRowSorter(true);
        return t;
    }

    private void setRows(JTable table, String[] columns, java.util.List<Object[]> rows) {
        table.setModel(new DefaultTableModel(rows.toArray(new Object[0][]), columns) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        });
        table.setFillsViewportHeight(true);
    }

    private void query(JTable table, String sql, String parameter, String... columns) {
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setString(1, parameter);
            try (ResultSet rs = ps.executeQuery()) {
                java.util.List<Object[]> rows = new java.util.ArrayList<>();
                while (rs.next()) {
                    Object[] row = new Object[columns.length];
                    for (int i = 0; i < columns.length; i++) row[i] = rs.getObject(i + 1);
                    rows.add(row);
                }
                setRows(table, columns, rows);
            }
        } catch (SQLException e) { sqlError(e); }
    }

    private String listFor(String sql, int id) throws SQLException {
        StringBuilder result = new StringBuilder();
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.append("  • ").append(rs.getString(1)).append("\n");
            }
        }
        return result.length() == 0 ? "  (No records found)\n" : result.toString();
    }

    private void showRelated(String title, String sql, int id, String... columns) {
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                java.util.List<Object[]> rows = new java.util.ArrayList<>();
                while (rs.next()) {
                    Object[] row = new Object[columns.length];
                    for (int i = 0; i < columns.length; i++) row[i] = rs.getObject(i + 1);
                    rows.add(row);
                }
                JTable t = table();
                setRows(t, columns, rows);
                JScrollPane scroll = new JScrollPane(t);
                scroll.setPreferredSize(new Dimension(650, 350));
                JOptionPane.showMessageDialog(frame, scroll, title + " (" + rows.size() + ")",
                    JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (SQLException e) { sqlError(e); }
    }

  //insert update delete etc
    private boolean update(String successMessage, String sql, Object... params) {
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                if (params[i] == null) ps.setNull(i + 1, Types.NULL);
                else ps.setObject(i + 1, params[i]);
            }
            if (ps.executeUpdate() == 0) { error("Nothing was changed. The record may no longer exist."); return false; }
            success(successMessage);
            return true;
        } catch (SQLException e) { sqlError(e); return false; }
    }

   
    private String[] form(String title, String[] labels, String[] values, boolean lockId) {
        JPanel panel = new JPanel(new GridLayout(labels.length, 2, 6, 6));
        JTextField[] fields = new JTextField[labels.length];
        for (int i = 0; i < labels.length; i++) {
            fields[i] = new JTextField(values[i], 22);
            if (i == 0 && lockId) fields[i].setEditable(false);
            panel.add(new JLabel(labels[i] + ":"));
            panel.add(fields[i]);
        }
        int result = JOptionPane.showConfirmDialog(frame, panel, title + "   (* = required)",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return null;
        String[] out = new String[labels.length];
        for (int i = 0; i < labels.length; i++) out[i] = fields[i].getText().trim();
        return out;
    }

   
    private Object val(String raw, String type, String label, boolean required) {
        if (raw.isEmpty()) {
            if (required) throw new IllegalArgumentException(label + " is required.");
            return null;
        }
        try {
            if (type.equals("int")) return Integer.valueOf(raw);
            if (type.equals("num")) return new BigDecimal(raw);
            if (type.equals("date")) return java.sql.Date.valueOf(raw);
            return raw;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(label + (type.equals("date")
                ? " must be a date like 2025-09-07." : " must be a number."));
        }
    }

    
    private String[] loadRow(String sql, int id, int count) {
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) { message("That record no longer exists."); return null; }
                String[] v = new String[count];
                for (int i = 0; i < count; i++) {
                    String s = rs.getString(i + 1);
                    v[i] = s == null ? "" : s;
                }
                return v;
            }
        } catch (SQLException e) { sqlError(e); return null; }
    }

    
    private Object[] keyLast(Object[] p) {
        Object[] out = new Object[p.length];
        System.arraycopy(p, 1, out, 0, p.length - 1);
        out[p.length - 1] = p[0];
        return out;
    }

    private String[] blank(int n) {
        String[] v = new String[n];
        java.util.Arrays.fill(v, "");
        return v;
    }

    private Integer selectedId(JTable t, String what) {
        int row = t.getSelectedRow();
        if (row < 0) { message("Select a " + what + " first."); return null; }
        int modelRow = t.convertRowIndexToModel(row);
        return Integer.valueOf(t.getModel().getValueAt(modelRow, 0).toString());
    }

    private boolean confirm(String text) {
        return JOptionPane.showConfirmDialog(frame, text + "\nThis cannot be undone.", "Please confirm",
            JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }


    private void message(String text) {
        JOptionPane.showMessageDialog(frame, text);
    }

    private void success(String text) {
        status.setForeground(new Color(0, 120, 0));
        status.setText(text);
    }

    private void error(String text) {
        status.setForeground(Color.RED);
        status.setText(text);
        JOptionPane.showMessageDialog(frame, text, "Invalid input", JOptionPane.WARNING_MESSAGE);
    }

   
    private void sqlError(SQLException e) {
        String code = e.getSQLState() == null ? "" : e.getSQLState();
        String detail = e.getMessage() == null ? "" : e.getMessage().split("\n")[0];
        String msg;
        if (code.equals("23505")) msg = "This record already exists.";
        else if (code.equals("23503") && detail.contains("update or delete"))
            msg = "Can't delete: other records still refer to this one ";
        else if (code.equals("23503")) msg = "One of the IDs entered doesn't exist";
        else if (code.equals("23502")) msg = "Missing required field";
        else if (code.equals("23514")) msg = "Value does not match constraints";
        else if (code.equals("22001")) msg = "value too long";
        else if (code.equals("P0001")) msg = "Rules blocked this change";   // raised by your triggers
        else if (code.startsWith("08")) msg = "Lost connection. Restart and retry";
        else msg = "Query failed.";
        if (status != null) { status.setForeground(Color.RED); status.setText(msg); }
        JOptionPane.showMessageDialog(frame, msg + "\n\nDetails: " + detail, "Database error", JOptionPane.ERROR_MESSAGE);
    }
}
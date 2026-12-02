/*
 * Template JAVA User Interface
 * =============================
 *
 * Database Management Systems
 * Department of Computer Science & Engineering
 * University of California - Riverside
 *
 * Target DBMS: 'Postgres'
 */

import java.sql.DriverManager;
import java.sql.Connection;
import java.sql.Statement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Types;
import java.sql.Date;
import java.sql.Array;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;

public class EmbeddedSQL {

   private Connection _connection = null;

   static BufferedReader in = new BufferedReader(
                                new InputStreamReader(System.in));

   public EmbeddedSQL (String dbname, String dbport, String user, String passwd) throws SQLException {
      System.out.print("Connecting to database...");
      try{
         String url = "jdbc:postgresql://localhost:" + dbport + "/" + dbname;
         System.out.println ("Connection URL: " + url + "\n");

         this._connection = DriverManager.getConnection(url, user, passwd);
         System.out.println("Done");
      }catch (Exception e){
         System.err.println("Error - Unable to Connect to Database: " + e.getMessage() );
         System.out.println("Make sure you started postgres on this machine");
         System.exit(-1);
      }
   }

   public Connection getConnection() {
      return this._connection;
   }

   public void executeUpdate (String sql) throws SQLException {
      Statement stmt = this._connection.createStatement ();
      stmt.executeUpdate (sql);
      stmt.close ();
   }

   public int executeQuery (String query) throws SQLException {
      Statement stmt = this._connection.createStatement ();
      ResultSet rs = stmt.executeQuery (query);
      int rowCount = printResultSet(rs);
      stmt.close ();
      return rowCount;
   }

   // Maximum safe character width for standard VS Code integrated terminal panes
   private static final int MAX_TERMINAL_WIDTH = 100;

   // Wraps long strings cleanly at word/delimiter boundaries so lines never overflow in VS Code terminal
   private static List<String> wrapText(String text, int maxWidth) {
      List<String> lines = new ArrayList<>();
      if (text == null) {
         lines.add("NULL");
         return lines;
      }
      if (maxWidth < 10) maxWidth = 10;
      String remaining = text.trim();
      if (remaining.isEmpty()) {
         lines.add("");
         return lines;
      }
      while (remaining.length() > maxWidth) {
         int breakIdx = -1;
         for (int i = maxWidth; i > maxWidth / 3; i--) {
            char c = remaining.charAt(i);
            if (c == ' ' || c == ',' || c == ';' || c == '|' || c == '/') {
               breakIdx = (c == ' ') ? i : i + 1;
               break;
            }
         }
         if (breakIdx <= 0) {
            breakIdx = maxWidth;
         }
         lines.add(remaining.substring(0, breakIdx).trim());
         remaining = remaining.substring(breakIdx).trim();
      }
      if (!remaining.isEmpty()) {
         lines.add(remaining);
      }
      return lines;
   }

   // Renders records vertically as clean key-value cards with wrapped values so wide tables never wrap awkwardly
   private static void printVerticalCardList(String[] headers, List<String[]> rows) {
      if (rows.isEmpty()) {
         System.out.println("(No records found)");
         return;
      }
      int maxLabelWidth = 0;
      for (String h : headers) {
         if (h.length() > maxLabelWidth) {
            maxLabelWidth = h.length();
         }
      }
      int valueWidth = Math.max(30, MAX_TERMINAL_WIDTH - maxLabelWidth - 6);
      int totalRows = rows.size();
      final int chunkSize = 20;
      boolean isPaginated = totalRows > chunkSize;

      for (int start = 0; start < totalRows; start += chunkSize) {
         int end = Math.min(start + chunkSize, totalRows);
         for (int idx = start; idx < end; idx++) {
            String[] row = rows.get(idx);
            System.out.println("================================================================================");
            System.out.println(" RECORD #" + (idx + 1) + (isPaginated ? " of " + totalRows : ""));
            System.out.println("================================================================================");
            for (int c = 0; c < headers.length; c++) {
               String val = (row[c] == null) ? "NULL" : row[c];
               List<String> wrapped = wrapText(val, valueWidth);
               System.out.printf("  %-" + maxLabelWidth + "s : %s%n", headers[c], wrapped.get(0));
               for (int w = 1; w < wrapped.size(); w++) {
                  System.out.printf("  %-" + maxLabelWidth + "s   %s%n", "", wrapped.get(w));
               }
            }
            System.out.println();
         }

         if (end < totalRows) {
            int nextEnd = Math.min(end + chunkSize, totalRows);
            System.out.println("--- Showing Records " + (start + 1) + " to " + end + " of " + totalRows + " ---");
            boolean shouldContinue = false;
            while (true) {
               System.out.print("Enter 1 to continue (Records " + (end + 1) + " to " + nextEnd + "), or 0 to stop: ");
               try {
                  String line = in.readLine();
                  if (line == null) {
                     shouldContinue = false;
                     break;
                  }
                  int nav = Integer.parseInt(line.trim());
                  if (nav == 1) {
                     System.out.println();
                     shouldContinue = true;
                     break;
                  } else if (nav == 0) {
                     System.out.println("(Stopped displaying remaining records)");
                     shouldContinue = false;
                     break;
                  } else {
                     System.out.println("Invalid input! Please enter 1 to continue or 0 to stop.");
                  }
               } catch (Exception e) {
                  System.out.println("Invalid input! Please enter 1 to continue or 0 to stop.");
               }
            }
            if (!shouldContinue) {
               break;
            }
         }
      }
   }

   public static int printResultSet(ResultSet rs) throws SQLException {
      ResultSetMetaData rsmd = rs.getMetaData();
      int numCol = rsmd.getColumnCount();

      // Store headers and compute initial column widths
      String[] headers = new String[numCol];
      int[] colWidths = new int[numCol];
      for (int i = 0; i < numCol; i++) {
         headers[i] = rsmd.getColumnLabel(i + 1);
         colWidths[i] = headers[i].length();
      }

      // Buffer all rows and expand column widths to fit the longest value in each column
      List<String[]> rows = new ArrayList<>();
      while (rs.next()) {
         String[] row = new String[numCol];
         for (int i = 0; i < numCol; i++) {
            String val = rs.getString(i + 1);
            if (val == null) {
               val = "NULL";
            }
            row[i] = val;
            if (val.length() > colWidths[i]) {
               colWidths[i] = val.length();
            }
         }
         rows.add(row);
      }

      if (rows.isEmpty()) {
         System.out.println("(No records found)");
         return 0;
      }

      // Calculate total rendered ASCII table width; switch to vertical cards if it exceeds terminal width
      int totalTableWidth = 1;
      for (int w : colWidths) {
         totalTableWidth += w + 3;
      }
      if (totalTableWidth > MAX_TERMINAL_WIDTH) {
         printVerticalCardList(headers, rows);
         return rows.size();
      }

      // Build horizontal border line (e.g., +-----+--------+-----------+)
      StringBuilder border = new StringBuilder("+");
      for (int w : colWidths) {
         for (int j = 0; j < w + 2; j++) {
            border.append("-");
         }
         border.append("+");
      }
      String borderLine = border.toString();

      // Print table header
      System.out.println(borderLine);
      System.out.print("|");
      for (int i = 0; i < numCol; i++) {
         System.out.printf(" %-" + colWidths[i] + "s |", headers[i]);
      }
      System.out.println();
      System.out.println(borderLine);

      // Print table rows
      for (String[] row : rows) {
         System.out.print("|");
         for (int i = 0; i < numCol; i++) {
            System.out.printf(" %-" + colWidths[i] + "s |", row[i]);
         }
         System.out.println();
      }
      System.out.println(borderLine);

      return rows.size();
   }

   public static void printFormattedAsciiTable(String[] headers, List<String[]> rows) {
      int numCol = headers.length;
      int[] colWidths = new int[numCol];
      for (int i = 0; i < numCol; i++) {
         colWidths[i] = headers[i].length();
      }
      for (String[] row : rows) {
         for (int i = 0; i < numCol; i++) {
            String val = (row[i] == null) ? "NULL" : row[i];
            row[i] = val;
            if (val.length() > colWidths[i]) {
               colWidths[i] = val.length();
            }
         }
      }
      if (rows.isEmpty()) {
         System.out.println("(No records found)");
         return;
      }

      // Automatically switch to vertical card layout if table width exceeds VS Code terminal width
      int totalTableWidth = 1;
      for (int w : colWidths) {
         totalTableWidth += w + 3;
      }
      if (totalTableWidth > MAX_TERMINAL_WIDTH) {
         printVerticalCardList(headers, rows);
         return;
      }

      StringBuilder border = new StringBuilder("+");
      for (int w : colWidths) {
         for (int j = 0; j < w + 2; j++) {
            border.append("-");
         }
         border.append("+");
      }
      String borderLine = border.toString();
      System.out.println(borderLine);
      System.out.print("|");
      for (int i = 0; i < numCol; i++) {
         System.out.printf(" %-" + colWidths[i] + "s |", headers[i]);
      }
      System.out.println();
      System.out.println(borderLine);
      for (String[] row : rows) {
         System.out.print("|");
         for (int i = 0; i < numCol; i++) {
            System.out.printf(" %-" + colWidths[i] + "s |", row[i]);
         }
         System.out.println();
      }
      System.out.println(borderLine);
   }

   public static int printDetailedResultSet(ResultSet rs) throws SQLException {
      ResultSetMetaData rsmd = rs.getMetaData();
      int numCol = rsmd.getColumnCount();

      // Compute max label width so scalar fields align cleanly
      int maxLabelWidth = 0;
      String[] labels = new String[numCol];
      int[] colTypes = new int[numCol];
      for (int i = 0; i < numCol; i++) {
         labels[i] = rsmd.getColumnLabel(i + 1);
         colTypes[i] = rsmd.getColumnType(i + 1);
         if (labels[i].length() > maxLabelWidth) {
            maxLabelWidth = labels[i].length();
         }
      }

      // Pre-format each record block so we know total count and can automatically paginate in 20-record chunks
      List<String> formattedRecords = new ArrayList<>();
      while (rs.next()) {
         StringBuilder sb = new StringBuilder();
         for (int i = 0; i < numCol; i++) {
            String label = labels[i];
            String val = rs.getString(i + 1);

            if (val == null) {
               sb.append(String.format("  %-" + maxLabelWidth + "s : NULL%n", label));
               continue;
            }

            // 1. PostgreSQL Array columns (e.g., list_of_plays, list_of_stats, schedule, field_goal_kick_lengths)
            if (colTypes[i] == Types.ARRAY) {
               sb.append(String.format("  %-" + maxLabelWidth + "s :%n", label));
               Array sqlArr = rs.getArray(i + 1);
               Object rawArr = (sqlArr != null) ? sqlArr.getArray() : null;
               if (rawArr instanceof Object[]) {
                  Object[] items = (Object[]) rawArr;
                  if (items.length == 0) {
                     sb.append("      (empty list)\n");
                  } else {
                     for (Object item : items) {
                        sb.append("      - ").append(item).append("\n");
                     }
                  }
               } else {
                  // Fallback for older JDBC drivers that return "{a,b,c}" as a String
                  String stripped = val.replaceAll("^\\{|\\}$", "");
                  if (stripped.isEmpty()) {
                     sb.append("      (empty list)\n");
                  } else {
                     for (String item : stripped.split(",")) {
                        sb.append("      - ").append(item.replaceAll("^\"|\"$", "").trim()).append("\n");
                     }
                  }
               }
            }
            // 2. Long semicolon-separated text logs (e.g., play_by_play, home_team_plays, away_team_plays)
            else if (val.contains(";") && val.length() > 45) {
               sb.append(String.format("  %-" + maxLabelWidth + "s :%n", label));
               for (String item : val.split(";")) {
                  String trimmed = item.trim();
                  if (!trimmed.isEmpty()) {
                     sb.append("      - ").append(trimmed).append("\n");
                  }
               }
            }
            // 3. Standard single-line attributes (wrapped cleanly if long so VS Code terminal never wraps mid-word)
            else {
               int valueWidth = Math.max(30, MAX_TERMINAL_WIDTH - maxLabelWidth - 6);
               List<String> wrapped = wrapText(val, valueWidth);
               sb.append(String.format("  %-" + maxLabelWidth + "s : %s%n", label, wrapped.get(0)));
               for (int w = 1; w < wrapped.size(); w++) {
                  sb.append(String.format("  %-" + maxLabelWidth + "s   %s%n", "", wrapped.get(w)));
               }
            }
         }
         formattedRecords.add(sb.toString());
      }

      int totalRows = formattedRecords.size();
      if (totalRows == 0) {
         System.out.println("(No records found)");
         return 0;
      }

      final int chunkSize = 20;
      boolean isPaginated = totalRows > chunkSize;

      for (int start = 0; start < totalRows; start += chunkSize) {
         int end = Math.min(start + chunkSize, totalRows);

         for (int idx = start; idx < end; idx++) {
            System.out.println("================================================================================");
            System.out.println(" RECORD #" + (idx + 1) + (isPaginated ? " of " + totalRows : ""));
            System.out.println("================================================================================");
            System.out.println(formattedRecords.get(idx));
         }

         if (end < totalRows) {
            int nextEnd = Math.min(end + chunkSize, totalRows);
            System.out.println("--- Showing Records " + (start + 1) + " to " + end + " of " + totalRows + " ---");
            boolean shouldContinue = false;
            while (true) {
               System.out.print("Enter 1 to continue (Records " + (end + 1) + " to " + nextEnd + "), or 0 to stop: ");
               try {
                  String line = in.readLine();
                  if (line == null) {
                     shouldContinue = false;
                     break;
                  }
                  int nav = Integer.parseInt(line.trim());
                  if (nav == 1) {
                     System.out.println();
                     shouldContinue = true;
                     break;
                  } else if (nav == 0) {
                     System.out.println("(Stopped displaying remaining records)");
                     shouldContinue = false;
                     break;
                  } else {
                     System.out.println("Invalid input! Please enter 1 to continue or 0 to stop.");
                  }
               } catch (Exception e) {
                  System.out.println("Invalid input! Please enter 1 to continue or 0 to stop.");
               }
            }
            if (!shouldContinue) {
               break;
            }
         }
      }

      return totalRows;
   }

   private static boolean hasListOrLongColumns(ResultSetMetaData rsmd) throws SQLException {
      int numCol = rsmd.getColumnCount();
      // Wide tables (more than 6 columns, such as Team_Players, Coaches, or cumulative stats)
      // overflow standard terminal widths and wrap awkwardly, so render them vertically.
      if (numCol > 6) {
         return true;
      }
      for (int i = 1; i <= numCol; i++) {
         int type = rsmd.getColumnType(i);
         String colName = rsmd.getColumnLabel(i).toLowerCase();
         if (type == Types.ARRAY
             || colName.contains("play")
             || colName.contains("list_")
             || colName.equals("schedule")
             || colName.equals("analysis")
             || colName.equals("game_plan")
             || colName.equals("diagnosis")) {
            return true;
         }
      }
      return false;
   }

   private static int printSmartResultSet(ResultSet rs) throws SQLException {
      if (hasListOrLongColumns(rs.getMetaData())) {
         return printDetailedResultSet(rs);
      } else {
         return printResultSet(rs);
      }
   }

   public void cleanup(){
      try{
         if (this._connection != null){
            this._connection.close ();
         }
      }catch (SQLException e){
         // ignored.
      }
   }


   public static void main (String[] args) {
      if (args.length != 3) {
         System.err.println (
            "Usage: " +
            "java [-classpath <classpath>] " +
            EmbeddedSQL.class.getName () +
            " <dbname> <port> <user>");
         return;
      }
      
      Greeting();
      EmbeddedSQL esql = null;
      try{
         Class.forName ("org.postgresql.Driver").newInstance ();
         String dbname = args[0];
         String dbport = args[1];
         String user = args[2];
         esql = new EmbeddedSQL (dbname, dbport, user, "");

         boolean keepon = true;
         while(keepon) {
            System.out.println("\nMAIN MENU");
            System.out.println("---------");
            System.out.println("0.  Insert a New Record into Any Table");
            System.out.println("1.  Search and Retrieve Records Across Any Table");
            System.out.println("2.  Update Existing Records in Any Table (Before & After View)");
            System.out.println("3.  Delete Records from Any Table (Constraint & Rule Checks)");
            System.out.println("4.  Player Performance & Roster Reports");
            System.out.println("5.  Compliance, Health & Eligibility Audits");
            System.out.println("6.  Operations, Attendance & Franchise Hierarchy");
            System.out.println("9.  Exit");

            switch (readChoice()){
               case 0: QueryExample(esql); break;
               case 1: Query1(esql); break;
               case 2: Query2(esql); break;
               case 3: Query3(esql); break;
               case 4: playerPerformanceSubmenu(esql); break;
               case 5: complianceHealthSubmenu(esql); break;
               case 6: operationsHierarchySubmenu(esql); break;
               case 9: keepon = false; break;
               default : System.out.println("Unrecognized choice!"); break;
            }
         }
      }catch(Exception e) {
         System.err.println (e.getMessage ());
      }finally{
         try{
            if(esql != null) {
               System.out.print("Disconnecting from database...");
               esql.cleanup ();
               System.out.println("Done\n\nBye !");
            }
         }catch (Exception e) {
            // ignored.
         }
      }
   }
   

   private static void playerPerformanceSubmenu(EmbeddedSQL esql) {
      boolean inSubmenu = true;
      while (inSubmenu) {
         System.out.println("\nPLAYER PERFORMANCE & ROSTER REPORTS");
         System.out.println("-----------------------------------");
         System.out.println("1. Positional Yardage Leaders Report (Above-Average Producers)");
         System.out.println("2. Special Teams Kicking & Return Summary (Home Players)");
         System.out.println("3. Roster Value & Performance Ranking by Unit (Cap Audit)");
         System.out.println("4. Complete Team Players & Cumulative Stats Report (All Units)");
         System.out.println("0. Return to Main Menu");

         switch (readChoice()) {
            case 1: Query7(esql); break;
            case 2: Query10(esql); break;
            case 3: Query13(esql); break;
            case 4: Query14(esql); break;
            case 0: inSubmenu = false; break;
            default: System.out.println("Unrecognized choice!"); break;
         }
      }
   }

   private static void complianceHealthSubmenu(EmbeddedSQL esql) {
      boolean inSubmenu = true;
      while (inSubmenu) {
         System.out.println("\nCOMPLIANCE, HEALTH & ELIGIBILITY AUDITS");
         System.out.println("---------------------------------------");
         System.out.println("1. Medical Report: Injured Players, Team Doctors & Trainers");
         System.out.println("2. NFL Compliance Audit Report (Roster, Cap & Eligibility Rules)");
         System.out.println("3. Game-Day Eligibility & Clearance Audit (Universal Check)");
         System.out.println("0. Return to Main Menu");

         switch (readChoice()) {
            case 1: Query4(esql); break;
            case 2: Query8(esql); break;
            case 3: Query12(esql); break;
            case 0: inSubmenu = false; break;
            default: System.out.println("Unrecognized choice!"); break;
         }
      }
   }

   private static void operationsHierarchySubmenu(EmbeddedSQL esql) {
      boolean inSubmenu = true;
      while (inSubmenu) {
         System.out.println("\nOPERATIONS, ATTENDANCE & FRANCHISE HIERARCHY");
         System.out.println("--------------------------------------------");
         System.out.println("1. Practice Unexcused Absences Report (Aggregates & Breakdown)");
         System.out.println("2. Stadium Operations Staffing Breakdown (Roles & Shift Coverage)");
         System.out.println("3. Franchise Hierarchy Report (Mentorship & Coaching Chain)");
         System.out.println("4. Opponent & Team Scouting Coverage (Analysts Focus Audit)");
         System.out.println("0. Return to Main Menu");

         switch (readChoice()) {
            case 1: Query5(esql); break;
            case 2: Query6(esql); break;
            case 3: Query9(esql); break;
            case 4: Query11(esql); break;
            case 0: inSubmenu = false; break;
            default: System.out.println("Unrecognized choice!"); break;
         }
      }
   }

   public static void Greeting(){
      System.out.println(
         "\n\n*******************************************************\n" +
         "              User Interface      	               \n" +
         "*******************************************************\n");
   }

   public static int readChoice() {
      int input;
      do {
         System.out.print("Please make your choice: ");
         try {
            input = Integer.parseInt(in.readLine().trim());
            break;
         }catch (Exception e) {
            System.out.println("Your input is invalid!");
         }
      }while (true);
      return input;
   }

   // =========================================================================
   // SHARED TABLE MENU DISPLAY
   // =========================================================================

   private static void printAllTablesMenu(String headerTitle) {
      System.out.println("\n--- " + headerTitle + " ---");
      System.out.println("Principal Entities:");
      System.out.println("  1. Managers                  6. Team_Doctors");
      System.out.println("  2. Team_Players              7. Trainers");
      System.out.println("  3. Opposing_Players          8. Regular_Staff");
      System.out.println("  4. Coaches                   9. Games");
      System.out.println("  5. Statistical_Team         10. Practices");
      System.out.println("Cumulative Statistics (1:1 Weak Entities):");
      System.out.println(" 11. Offensive_Stats_Home     14. Defensive_Stats_Away");
      System.out.println(" 12. Offensive_Stats_Away     15. Special_Teams_Stats_Home");
      System.out.println(" 13. Defensive_Stats_Home     16. Special_Teams_Stats_Away");
      System.out.println("Associative & Event Logs:");
      System.out.println(" 17. Who_Coaches              22. Analyze_Opposing");
      System.out.println(" 18. Coach_In_Game            23. Practices_In");
      System.out.println(" 19. Team_Plays               24. Manages_reg_staff");
      System.out.println(" 20. Opposing_Plays           25. Inspects");
      System.out.println(" 21. Analyze_Team             26. Works_on");
      System.out.println("  0. Cancel / Return to Main Menu");
   }

   // =========================================================================
   // INPUT VALIDATION HELPERS
   // =========================================================================

   private static String readRequiredString(String prompt) throws IOException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (val != null && !val.trim().isEmpty()) {
            return val.trim().toLowerCase();
         }
         System.out.println("  [Error] This field is required and cannot be empty.");
      }
   }

   private static String readOptionalString(String prompt) throws IOException {
      System.out.print(prompt);
      String val = in.readLine();
      if (isNullSentinel(val)) {
         return null;
      }
      return val.trim().toLowerCase();
   }

   private static boolean isNullSentinel(String val) {
      if (val == null) return true;
      String t = val.trim().toLowerCase();
      return t.isEmpty() || t.equals("na") || t.equals("n/a") || t.equals("null") || t.equals("none");
   }

   private static Integer readInt(String prompt, boolean required, Integer min, Integer max) throws IOException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isNullSentinel(val)) {
            if (!required) return null;
            System.out.println("  [Error] Integer value is required.");
            continue;
         }
         try {
            int parsed = Integer.parseInt(val.trim());
            if (min != null && parsed < min) {
               System.out.println("  [Error] Value must be >= " + min + ".");
               continue;
            }
            if (max != null && parsed > max) {
               System.out.println("  [Error] Value must be <= " + max + ".");
               continue;
            }
            return parsed;
         } catch (NumberFormatException e) {
            System.out.println("  [Error] Invalid integer format.");
         }
      }
   }

   private static int readIntWithDefault(String prompt, int defaultVal, Integer min, Integer max) throws IOException {
      Integer res = readInt(prompt, false, min, max);
      return (res == null) ? defaultVal : res;
   }

   private static Double readDouble(String prompt, boolean required, Double min, boolean strictMin) throws IOException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isNullSentinel(val)) {
            if (!required) return null;
            System.out.println("  [Error] Numeric value is required.");
            continue;
         }
         try {
            double parsed = Double.parseDouble(val.trim());
            if (min != null) {
               if (strictMin && parsed <= min) {
                  System.out.println("  [Error] Value must be > " + min + ".");
                  continue;
               } else if (!strictMin && parsed < min) {
                  System.out.println("  [Error] Value must be >= " + min + ".");
                  continue;
               }
            }
            return parsed;
         } catch (NumberFormatException e) {
            System.out.println("  [Error] Invalid decimal/numeric format.");
         }
      }
   }

   private static double readDoubleWithDefault(String prompt, double defaultVal, Double min, boolean strictMin) throws IOException {
      Double res = readDouble(prompt, false, min, strictMin);
      return (res == null) ? defaultVal : res;
   }

   private static Boolean readBoolean(String prompt, boolean required) throws IOException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isNullSentinel(val)) {
            if (!required) return null;
            System.out.println("  [Error] Boolean value is required (true/false or yes/no).");
            continue;
         }
         String trimmed = val.trim().toLowerCase();
         if (trimmed.equals("true") || trimmed.equals("t") || trimmed.equals("yes") || trimmed.equals("y") || trimmed.equals("1")) {
            return true;
         }
         if (trimmed.equals("false") || trimmed.equals("f") || trimmed.equals("no") || trimmed.equals("n") || trimmed.equals("0")) {
            return false;
         }
         System.out.println("  [Error] Invalid boolean. Enter true/false or yes/no.");
      }
   }

   private static Date readDate(String prompt, boolean required) throws IOException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isNullSentinel(val)) {
            if (!required) return null;
            System.out.println("  [Error] Date is required (YYYY-MM-DD).");
            continue;
         }
         try {
            return Date.valueOf(val.trim());
         } catch (IllegalArgumentException e) {
            System.out.println("  [Error] Invalid date format. Please use YYYY-MM-DD (e.g., 2026-09-15).");
         }
      }
   }

   private static String readEnum(String prompt, boolean required, List<String> allowedValues) throws IOException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isNullSentinel(val)) {
            if (!required) return null;
            System.out.println("  [Error] Selection is required. Allowed: " + allowedValues);
            continue;
         }
         String trimmed = val.trim();
         for (String allowed : allowedValues) {
            if (allowed.equalsIgnoreCase(trimmed)) {
               return allowed;
            }
         }
         System.out.println("  [Error] Invalid option. Must be one of: " + allowedValues);
      }
   }

   private static Integer[] readIntArray(String prompt) throws IOException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (val == null || val.trim().isEmpty()) {
            return null;
         }
         String[] parts = val.split(",");
         Integer[] result = new Integer[parts.length];
         boolean valid = true;
         for (int i = 0; i < parts.length; i++) {
            try {
               result[i] = Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException e) {
               System.out.println("  [Error] Invalid integer in comma-separated list: '" + parts[i].trim() + "'");
               valid = false;
               break;
            }
         }
         if (valid) return result;
      }
   }

   private static String[] readStringArray(String prompt) throws IOException {
      System.out.print(prompt);
      String val = in.readLine();
      if (val == null || val.trim().isEmpty()) {
         return null;
      }
      String[] parts = val.split(",");
      List<String> cleaned = new ArrayList<>();
      for (String p : parts) {
         if (!p.trim().isEmpty()) {
            cleaned.add(p.trim().toLowerCase());
         }
      }
      return cleaned.isEmpty() ? null : cleaned.toArray(new String[0]);
   }

   private static void setNullableInt(PreparedStatement ps, int idx, Integer val) throws SQLException {
      if (val == null) ps.setNull(idx, Types.INTEGER);
      else ps.setInt(idx, val);
   }

   private static void setNullableDouble(PreparedStatement ps, int idx, Double val) throws SQLException {
      if (val == null) ps.setNull(idx, Types.DOUBLE);
      else ps.setDouble(idx, val);
   }

   private static void setNullableBoolean(PreparedStatement ps, int idx, Boolean val) throws SQLException {
      if (val == null) ps.setNull(idx, Types.BOOLEAN);
      else ps.setBoolean(idx, val);
   }

   private static void setNullableDate(PreparedStatement ps, int idx, Date val) throws SQLException {
      if (val == null) ps.setNull(idx, Types.DATE);
      else ps.setDate(idx, val);
   }

   private static void setNullableString(PreparedStatement ps, int idx, String val) throws SQLException {
      if (val == null) ps.setNull(idx, Types.VARCHAR);
      else ps.setString(idx, val);
   }

   private static void setNullableIntArray(Connection conn, PreparedStatement ps, int idx, Integer[] val) throws SQLException {
      if (val == null) {
         ps.setNull(idx, Types.ARRAY);
      } else {
         Array sqlArray = conn.createArrayOf("integer", val);
         ps.setArray(idx, sqlArray);
      }
   }

   private static void setNullableStringArray(Connection conn, PreparedStatement ps, int idx, String[] val, String pgBaseType) throws SQLException {
      if (val == null) {
         ps.setNull(idx, Types.ARRAY);
      } else {
         Array sqlArray = conn.createArrayOf(pgBaseType, val);
         ps.setArray(idx, sqlArray);
      }
   }

   // =========================================================================
   // QUERY 0: INSERT RECORDS INTO ANY TABLE IN THE SCHEMA
   // =========================================================================

   public static void QueryExample(EmbeddedSQL esql) {
      printAllTablesMenu("INSERT RECORD INTO TABLE");

      int choice = readChoice();
      if (choice == 0) return;

      Connection conn = esql.getConnection();
      try {
         switch (choice) {
            case 1:  insertManager(conn); break;
            case 2:  insertTeamPlayer(conn); break;
            case 3:  insertOpposingPlayer(conn); break;
            case 4:  insertCoach(conn); break;
            case 5:  insertStatisticalTeam(conn); break;
            case 6:  insertTeamDoctor(conn); break;
            case 7:  insertTrainer(conn); break;
            case 8:  insertRegularStaff(conn); break;
            case 9:  insertGame(conn); break;
            case 10: insertPractice(conn); break;
            case 11: insertOffensiveStats(conn, "Offensive_Stats_Home", "pid"); break;
            case 12: insertOffensiveStats(conn, "Offensive_Stats_Away", "opid"); break;
            case 13: insertDefensiveStats(conn, "Defensive_Stats_Home", "pid"); break;
            case 14: insertDefensiveStats(conn, "Defensive_Stats_Away", "opid"); break;
            case 15: insertSpecialTeamsStats(conn, "Special_Teams_Stats_Home", "pid"); break;
            case 16: insertSpecialTeamsStats(conn, "Special_Teams_Stats_Away", "opid"); break;
            case 17: insertWhoCoaches(conn); break;
            case 18: insertCoachInGame(conn); break;
            case 19: insertPlays(conn, "Team_Plays", "pid"); break;
            case 20: insertPlays(conn, "Opposing_Plays", "opid"); break;
            case 21: insertAnalyze(conn, "Analyze_Team", "pid"); break;
            case 22: insertAnalyze(conn, "Analyze_Opposing", "opid"); break;
            case 23: insertPracticesIn(conn); break;
            case 24: insertManagesRegStaff(conn); break;
            case 25: insertInspects(conn); break;
            case 26: insertWorksOn(conn); break;
            default: System.out.println("Invalid table selection."); break;
         }
      } catch (SQLException e) {
         System.err.println("\n[Database Error] Insert failed (SQLState: " + e.getSQLState() + "):");
         System.err.println("  " + e.getMessage());
      } catch (IOException e) {
         System.err.println("\n[Input Error] Failed reading input: " + e.getMessage());
      }
   }

   // --- 1. PRINCIPAL ENTITIES ---

   private static void insertManager(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Managers (Press Enter to skip optional fields) --");
      int mid = readInt("Manager ID (mid, required int): ", true, null, null);
      String fname = readRequiredString("First Name (required): ");
      String lname = readRequiredString("Last Name (required): ");
      Integer age = readInt("Age (optional, >= 18): ", false, 18, null);
      Double salary = readDouble("Salary (optional, >= 0): ", false, 0.0, false);
      String rank = readOptionalString("Rank (optional): ");
      Date hireDate = readDate("Hire Date (optional, YYYY-MM-DD): ", false);
      Integer exp = readInt("Experience in years (optional, >= 0): ", false, 0, null);

      String sql = "INSERT INTO Managers (mid, fname, lname, age, salary, rank, hire_date, experience) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, mid);
         ps.setString(2, fname);
         ps.setString(3, lname);
         setNullableInt(ps, 4, age);
         setNullableDouble(ps, 5, salary);
         setNullableString(ps, 6, rank);
         setNullableDate(ps, 7, hireDate);
         setNullableInt(ps, 8, exp);
         ps.executeUpdate();
         System.out.println("Success: Manager record inserted.");
      }
   }

   private static void insertTeamPlayer(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Team_Players (Press Enter to skip optional fields) --");
      int pid = readInt("Player ID (pid, required int): ", true, null, null);
      String fname = readRequiredString("First Name (required): ");
      String lname = readRequiredString("Last Name (required): ");
      Double height = readDouble("Height (optional, > 0): ", false, 0.0, true);
      Double weight = readDouble("Weight (optional, > 0): ", false, 0.0, true);
      Integer age = readInt("Age (optional, >= 18): ", false, 18, null);
      Double salary = readDouble("Salary (optional, >= 0): ", false, 0.0, false);
      Date hireDate = readDate("Hire Date (optional, YYYY-MM-DD): ", false);
      Integer exp = readInt("Experience in years (optional, >= 0): ", false, 0, null);
      String healthStatus = readOptionalString("Health Status (optional, defaults to 'Healthy'): ");
      if (healthStatus == null) healthStatus = "healthy";
      String squad = readEnum("Roster Type (required: 'Regular' or 'Practice Squad'): ",
                              true, Arrays.asList("regular", "practice squad"));
      Integer jersey = readInt("Jersey Number (optional, 0-99): ", false, 0, 99);
      String positions = readRequiredString("Positions (required, e.g., 'QB' or 'WR, KR'): ").toLowerCase();
      int mid = readInt("Manager ID (mid, required existing Manager ID): ", true, null, null);
      Integer mentorPid = readInt("Mentor Player ID (optional existing pid, != pid, or 'na' for none): ", false, null, null);

      if (mentorPid != null && mentorPid == pid) {
         System.out.println("  [Error] Validation failed: A player cannot mentor themselves (mentor_pid == pid).");
         return;
      }

      String sql = "INSERT INTO Team_Players (pid, fname, lname, height, weight, age, salary, hire_date, " +
                   "experience, health_status, regular_practice_squad, jersey_number, positions, mid, mentor_pid) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, pid);
         ps.setString(2, fname);
         ps.setString(3, lname);
         setNullableDouble(ps, 4, height);
         setNullableDouble(ps, 5, weight);
         setNullableInt(ps, 6, age);
         setNullableDouble(ps, 7, salary);
         setNullableDate(ps, 8, hireDate);
         setNullableInt(ps, 9, exp);
         ps.setString(10, healthStatus);
         ps.setString(11, squad);
         setNullableInt(ps, 12, jersey);
         ps.setString(13, positions);
         ps.setInt(14, mid);
         setNullableInt(ps, 15, mentorPid);
         ps.executeUpdate();
         System.out.println("Success: Team_Players record inserted.");
      }
   }

   private static void insertOpposingPlayer(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Opposing_Players (Press Enter to skip optional fields) --");
      int opid = readInt("Opposing Player ID (opid, required int): ", true, null, null);
      String fname = readRequiredString("First Name (required): ");
      String lname = readRequiredString("Last Name (required): ");
      Double height = readDouble("Height (optional, > 0): ", false, 0.0, true);
      Double weight = readDouble("Weight (optional, > 0): ", false, 0.0, true);
      Integer age = readInt("Age (optional, >= 18): ", false, 18, null);
      Integer exp = readInt("Experience in years (optional, >= 0): ", false, 0, null);
      String team = readRequiredString("Opposing Team Name (required): ");
      String positions = readRequiredString("Positions (required, e.g., 'CB' or 'DE, EDGE'): ").toLowerCase();

      String sql = "INSERT INTO Opposing_Players (opid, fname, lname, height, weight, age, experience, team, positions) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, opid);
         ps.setString(2, fname);
         ps.setString(3, lname);
         setNullableDouble(ps, 4, height);
         setNullableDouble(ps, 5, weight);
         setNullableInt(ps, 6, age);
         setNullableInt(ps, 7, exp);
         ps.setString(8, team);
         ps.setString(9, positions);
         ps.executeUpdate();
         System.out.println("Success: Opposing_Players record inserted.");
      }
   }

   private static void insertCoach(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Coaches (Press Enter to skip optional fields) --");
      int cid = readInt("Coach ID (cid, required int): ", true, null, null);
      String fname = readRequiredString("First Name (required): ");
      String lname = readRequiredString("Last Name (required): ");
      Double salary = readDouble("Salary (optional, >= 0): ", false, 0.0, false);
      Integer age = readInt("Age (optional, >= 18): ", false, 18, null);
      String gender = readOptionalString("Gender (optional): ");
      Date hireDate = readDate("Hire Date (optional, YYYY-MM-DD): ", false);
      Integer exp = readInt("Experience in years (optional, >= 0): ", false, 0, null);
      String position = readRequiredString("Coaching Title/Position (required, e.g., 'Head Coach'): ");
      String unit = readEnum("Unit (optional: 'Offensive', 'Defensive', 'Special Teams', 'Both'): ",
                             false, Arrays.asList("offensive", "defensive", "special teams", "both"));
      int mid = readInt("Manager ID (mid, required existing Manager ID): ", true, null, null);
      Integer reportsTo = readInt("Reports To Coach ID (optional existing cid, != cid): ", false, null, null);

      if (reportsTo != null && reportsTo == cid) {
         System.out.println("  [Error] Validation failed: A coach cannot report to themselves (reports_to_cid == cid).");
         return;
      }

      String sql = "INSERT INTO Coaches (cid, fname, lname, salary, age, gender, hire_date, experience, " +
                   "position, defensive_offensive, mid, reports_to_cid) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, cid);
         ps.setString(2, fname);
         ps.setString(3, lname);
         setNullableDouble(ps, 4, salary);
         setNullableInt(ps, 5, age);
         setNullableString(ps, 6, gender);
         setNullableDate(ps, 7, hireDate);
         setNullableInt(ps, 8, exp);
         ps.setString(9, position);
         setNullableString(ps, 10, unit);
         ps.setInt(11, mid);
         setNullableInt(ps, 12, reportsTo);
         ps.executeUpdate();
         System.out.println("Success: Coaches record inserted.");
      }
   }

   private static void insertStatisticalTeam(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Statistical_Team (Press Enter to skip optional fields) --");
      int stid = readInt("Analyst ID (stid, required int): ", true, null, null);
      String fname = readRequiredString("First Name (required): ");
      String lname = readRequiredString("Last Name (required): ");
      Double salary = readDouble("Salary (optional, >= 0): ", false, 0.0, false);
      Date hireDate = readDate("Hire Date (optional, YYYY-MM-DD): ", false);
      Integer exp = readInt("Experience in years (optional, >= 0): ", false, 0, null);
      String focus = readEnum("Focus (required: 'Offensive', 'Defensive', 'Both'): ",
                              true, Arrays.asList("offensive", "defensive", "both"));

      String sql = "INSERT INTO Statistical_Team (stid, fname, lname, salary, hire_date, experience, focus) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, stid);
         ps.setString(2, fname);
         ps.setString(3, lname);
         setNullableDouble(ps, 4, salary);
         setNullableDate(ps, 5, hireDate);
         setNullableInt(ps, 6, exp);
         ps.setString(7, focus);
         ps.executeUpdate();
         System.out.println("Success: Statistical_Team record inserted.");
      }
   }

   private static void insertTeamDoctor(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Team_Doctors (Press Enter to skip optional fields) --");
      int did = readInt("Doctor ID (did, required int): ", true, null, null);
      String fname = readRequiredString("First Name (required): ");
      String lname = readRequiredString("Last Name (required): ");
      Double salary = readDouble("Salary (optional, >= 0): ", false, 0.0, false);
      Integer age = readInt("Age (optional, >= 18): ", false, 18, null);
      String gender = readOptionalString("Gender (optional): ");
      Date hireDate = readDate("Hire Date (optional, YYYY-MM-DD): ", false);
      Integer exp = readInt("Experience in years (optional, >= 0): ", false, 0, null);
      String speciality = readOptionalString("Speciality (optional): ");

      String sql = "INSERT INTO Team_Doctors (did, fname, lname, salary, age, gender, hire_date, experience, speciality) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, did);
         ps.setString(2, fname);
         ps.setString(3, lname);
         setNullableDouble(ps, 4, salary);
         setNullableInt(ps, 5, age);
         setNullableString(ps, 6, gender);
         setNullableDate(ps, 7, hireDate);
         setNullableInt(ps, 8, exp);
         setNullableString(ps, 9, speciality);
         ps.executeUpdate();
         System.out.println("Success: Team_Doctors record inserted.");
      }
   }

   private static void insertTrainer(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Trainers (Press Enter to skip optional fields) --");
      int tid = readInt("Trainer ID (tid, required int): ", true, null, null);
      String fname = readRequiredString("First Name (required): ");
      String lname = readRequiredString("Last Name (required): ");
      Double salary = readDouble("Salary (optional, >= 0): ", false, 0.0, false);
      Integer age = readInt("Age (optional, >= 18): ", false, 18, null);
      String gender = readOptionalString("Gender (optional): ");
      Date hireDate = readDate("Hire Date (optional, YYYY-MM-DD): ", false);
      Integer exp = readInt("Experience in years (optional, >= 0): ", false, 0, null);

      String sql = "INSERT INTO Trainers (tid, fname, lname, salary, age, gender, hire_date, experience) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, tid);
         ps.setString(2, fname);
         ps.setString(3, lname);
         setNullableDouble(ps, 4, salary);
         setNullableInt(ps, 5, age);
         setNullableString(ps, 6, gender);
         setNullableDate(ps, 7, hireDate);
         setNullableInt(ps, 8, exp);
         ps.executeUpdate();
         System.out.println("Success: Trainers record inserted.");
      }
   }

   private static void insertRegularStaff(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Regular_Staff (Press Enter to skip optional fields) --");
      System.out.println("  [Note] Every Regular_Staff member must be assigned a supervising manager (Manages_reg_staff).");
      int jib = readInt("Staff ID (jib, required int): ", true, null, null);
      String fname = readRequiredString("First Name (required): ");
      String lname = readRequiredString("Last Name (required): ");
      Double salary = readDouble("Salary (optional, >= 0): ", false, 0.0, false);
      Integer age = readInt("Age (optional, >= 16): ", false, 16, null);
      Integer exp = readInt("Experience in years (optional, >= 0): ", false, 0, null);
      String jobTitle = readRequiredString("Job Title (required): ");
      String gender = readOptionalString("Gender (optional): ");

      // Mandatory supervising manager details to satisfy trg_require_regular_staff_manager
      int mid = readInt("Supervising Manager ID (mid, required existing Manager ID): ", true, null, null);
      Integer days = readInt("Days per week (optional, 1-7): ", false, 1, 7);
      String[] schedule = readStringArray("Schedule (optional comma-separated, e.g., Mon 9-5, Wed 9-5): ");

      String staffSql = "INSERT INTO Regular_Staff (jib, fname, lname, salary, age, experience, job_title, gender) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
      String manageSql = "INSERT INTO Manages_reg_staff (mid, jib, days, schedule) VALUES (?, ?, ?, ?)";

      boolean prevAutoCommit = conn.getAutoCommit();
      conn.setAutoCommit(false);
      try {
         try (PreparedStatement ps = conn.prepareStatement(staffSql)) {
            ps.setInt(1, jib);
            ps.setString(2, fname);
            ps.setString(3, lname);
            setNullableDouble(ps, 4, salary);
            setNullableInt(ps, 5, age);
            setNullableInt(ps, 6, exp);
            ps.setString(7, jobTitle);
            setNullableString(ps, 8, gender);
            ps.executeUpdate();
         }
         try (PreparedStatement ps2 = conn.prepareStatement(manageSql)) {
            ps2.setInt(1, mid);
            ps2.setInt(2, jib);
            setNullableInt(ps2, 3, days);
            setNullableStringArray(conn, ps2, 4, schedule, "varchar");
            ps2.executeUpdate();
         }
         conn.commit();
         System.out.println("Success: Regular_Staff record and Manages_reg_staff assignment inserted.");
      } catch (SQLException e) {
         conn.rollback();
         throw e;
      } finally {
         conn.setAutoCommit(prevAutoCommit);
      }
   }

   private static void insertGame(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Games (Press Enter to skip optional fields) --");
      int gid = readInt("Game ID (gid, required int): ", true, null, null);
      Date gameDate = readDate("Date of Game (required, unique YYYY-MM-DD): ", true);
      String homeTeam = readRequiredString("Home Team (required): ");
      String awayTeam = readRequiredString("Away Team (required): ");
      String playByPlay = readOptionalString("Play-by-Play Notes (optional): ");
      String homePlays = readOptionalString("Home Team Plays (optional): ");
      String awayPlays = readOptionalString("Away Team Plays (optional): ");

      String sql = "INSERT INTO Games (gid, date_of_game, home_team, away_team, play_by_play, home_team_plays, away_team_plays) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, gid);
         ps.setDate(2, gameDate);
         ps.setString(3, homeTeam);
         ps.setString(4, awayTeam);
         setNullableString(ps, 5, playByPlay);
         setNullableString(ps, 6, homePlays);
         setNullableString(ps, 7, awayPlays);
         ps.executeUpdate();
         System.out.println("Success: Games record inserted.");
      }
   }

   private static void insertPractice(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Practices --");
      Date practiceDate = readDate("Date of Practice (required, YYYY-MM-DD): ", true);
      String session = readEnum("Session (required: 'Morning' or 'Afternoon'): ",
                                true, Arrays.asList("morning", "afternoon"));

      String sql = "INSERT INTO Practices (date_of_practice, morning_afternoon) VALUES (?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setDate(1, practiceDate);
         ps.setString(2, session);
         ps.executeUpdate();
         System.out.println("Success: Practices record inserted.");
      }
   }

   // --- 2. 1:1 CUMULATIVE STATISTICS TABLES ---

   private static void insertOffensiveStats(Connection conn, String tableName, String idCol) throws SQLException, IOException {
      System.out.println("\n-- Insert into " + tableName + " (Press Enter to default numeric stats to 0) --");
      int id = readInt("Player ID (" + idCol + ", required existing player ID): ", true, null, null);
      int snaps = readIntWithDefault("Snaps Played (>= 0, default 0): ", 0, 0, null);
      int passAtt = readIntWithDefault("Passing Attempts (>= 0, default 0): ", 0, 0, null);
      int comp = readIntWithDefault("Completions (>= 0, default 0): ", 0, 0, null);
      int passYds = readIntWithDefault("Passing Yards (signed int, default 0): ", 0, null, null);
      int rushAtt = readIntWithDefault("Rushing Attempts (>= 0, default 0): ", 0, 0, null);
      int rushYds = readIntWithDefault("Rushing Yards (signed int, default 0): ", 0, null, null);
      int targets = readIntWithDefault("Targets (>= 0, default 0): ", 0, 0, null);
      int catches = readIntWithDefault("Catches (>= 0, default 0): ", 0, 0, null);
      int recYds = readIntWithDefault("Receiving Yards (signed int, default 0): ", 0, null, null);
      int blockAtt = readIntWithDefault("Blocking Attempts (>= 0, default 0): ", 0, 0, null);
      int sacksAllowed = readIntWithDefault("Sacks Allowed (>= 0, default 0): ", 0, 0, null);
      int pressuresAllowed = readIntWithDefault("Pressures Allowed (>= 0, default 0): ", 0, 0, null);
      double ydsBehind = readDoubleWithDefault("Yards Gained Behind (signed float, default 0): ", 0.0, null, false);
      int fumbles = readIntWithDefault("Fumbles (>= 0, default 0): ", 0, 0, null);
      int penalties = readIntWithDefault("Penalties (>= 0, default 0): ", 0, 0, null);

      String sql = "INSERT INTO " + tableName + " (" + idCol + ", snaps_played, passing_attempts, completions, " +
                   "passing_yards, rushing_attempts, rushing_yards, targets, catches, receiving_yards, " +
                   "blocking_attempts, sacks_allowed, pressures_allowed, yards_gained_behind, fumbles, penalties) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, id);
         ps.setInt(2, snaps);
         ps.setInt(3, passAtt);
         ps.setInt(4, comp);
         ps.setInt(5, passYds);
         ps.setInt(6, rushAtt);
         ps.setInt(7, rushYds);
         ps.setInt(8, targets);
         ps.setInt(9, catches);
         ps.setInt(10, recYds);
         ps.setInt(11, blockAtt);
         ps.setInt(12, sacksAllowed);
         ps.setInt(13, pressuresAllowed);
         ps.setDouble(14, ydsBehind);
         ps.setInt(15, fumbles);
         ps.setInt(16, penalties);
         ps.executeUpdate();
         System.out.println("Success: " + tableName + " record inserted.");
      }
   }

   private static void insertDefensiveStats(Connection conn, String tableName, String idCol) throws SQLException, IOException {
      System.out.println("\n-- Insert into " + tableName + " (Press Enter to default numeric stats to 0) --");
      int id = readInt("Player ID (" + idCol + ", required existing player ID): ", true, null, null);
      int snaps = readIntWithDefault("Snaps Played (>= 0, default 0): ", 0, 0, null);
      int tackles = readIntWithDefault("Tackles (>= 0, default 0): ", 0, 0, null);
      double sacks = readDoubleWithDefault("Sacks (>= 0, e.g. 1.5, default 0): ", 0.0, 0.0, false);
      int pressures = readIntWithDefault("Pressures (>= 0, default 0): ", 0, 0, null);
      int passDef = readIntWithDefault("Pass Deflections (>= 0, default 0): ", 0, 0, null);
      int ints = readIntWithDefault("Interceptions (>= 0, default 0): ", 0, 0, null);
      int ff = readIntWithDefault("Fumbles Forced (>= 0, default 0): ", 0, 0, null);
      int fr = readIntWithDefault("Fumbles Recovered (>= 0, default 0): ", 0, 0, null);
      int penalties = readIntWithDefault("Penalties (>= 0, default 0): ", 0, 0, null);

      String sql = "INSERT INTO " + tableName + " (" + idCol + ", snaps_played, tackles, sacks, pressures, " +
                   "pass_deflections, interceptions, fumbles_forced, fumbles_recovered, penalties) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, id);
         ps.setInt(2, snaps);
         ps.setInt(3, tackles);
         ps.setDouble(4, sacks);
         ps.setInt(5, pressures);
         ps.setInt(6, passDef);
         ps.setInt(7, ints);
         ps.setInt(8, ff);
         ps.setInt(9, fr);
         ps.setInt(10, penalties);
         ps.executeUpdate();
         System.out.println("Success: " + tableName + " record inserted.");
      }
   }

   private static void insertSpecialTeamsStats(Connection conn, String tableName, String idCol) throws SQLException, IOException {
      System.out.println("\n-- Insert into " + tableName + " (Press Enter to skip/default to 0) --");
      int id = readInt("Player ID (" + idCol + ", required existing player ID): ", true, null, null);
      int snaps = readIntWithDefault("Snaps Played (>= 0, default 0): ", 0, 0, null);
      int puntAtt = readIntWithDefault("Punt Attempts (>= 0, default 0): ", 0, 0, null);
      int puntYds = readIntWithDefault("Punt Yards (signed int, default 0): ", 0, null, null);
      int fgAtt = readIntWithDefault("Field Goal Attempts (>= 0, default 0): ", 0, 0, null);
      int fgMade = readIntWithDefault("Field Goals Made (>= 0, default 0): ", 0, 0, null);
      Integer[] fgLengths = readIntArray("Field Goal Kick Lengths (optional comma-separated ints, e.g., 42, 35, 51): ");
      int xpAtt = readIntWithDefault("Extra Point Attempts (>= 0, default 0): ", 0, 0, null);
      int xpMade = readIntWithDefault("Extra Points Made (>= 0, default 0): ", 0, 0, null);
      int puntsBlocked = readIntWithDefault("Punts Blocked (>= 0, default 0): ", 0, 0, null);
      int krYds = readIntWithDefault("Kick Return Yards (signed int, default 0): ", 0, null, null);
      int prYds = readIntWithDefault("Punt Return Yards (signed int, default 0): ", 0, null, null);
      int penalties = readIntWithDefault("Penalties (>= 0, default 0): ", 0, 0, null);

      String sql = "INSERT INTO " + tableName + " (" + idCol + ", snaps_played, punt_attempts, punt_yards, " +
                   "field_goal_attempts, field_goals_made, field_goal_kick_lengths, extra_point_attempts, " +
                   "extra_points_made, punts_blocked, kick_return_yards, punt_return_yards, penalties) " +
                   "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, id);
         ps.setInt(2, snaps);
         ps.setInt(3, puntAtt);
         ps.setInt(4, puntYds);
         ps.setInt(5, fgAtt);
         ps.setInt(6, fgMade);
         setNullableIntArray(conn, ps, 7, fgLengths);
         ps.setInt(8, xpAtt);
         ps.setInt(9, xpMade);
         ps.setInt(10, puntsBlocked);
         ps.setInt(11, krYds);
         ps.setInt(12, prYds);
         ps.setInt(13, penalties);
         ps.executeUpdate();
         System.out.println("Success: " + tableName + " record inserted.");
      }
   }

   // --- 3. MANY-TO-MANY ASSOCIATIVE & EVENT LOG TABLES ---

   private static void insertWhoCoaches(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Who_Coaches (Press Enter to skip optional fields) --");
      int cid = readInt("Coach ID (cid, required existing cid): ", true, null, null);
      int pid = readInt("Player ID (pid, required existing pid): ", true, null, null);
      String affiliation = readOptionalString("Affiliation (optional): ");
      String gamePlan = readOptionalString("Game Plan (optional): ");
      Date date = readDate("Date (required, YYYY-MM-DD): ", true);

      String sql = "INSERT INTO Who_Coaches (cid, pid, affiliation, game_plan, date) VALUES (?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, cid);
         ps.setInt(2, pid);
         setNullableString(ps, 3, affiliation);
         setNullableString(ps, 4, gamePlan);
         ps.setDate(5, date);
         ps.executeUpdate();
         System.out.println("Success: Who_Coaches record inserted.");
      }
   }

   private static void insertCoachInGame(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Coach_In_Game --");
      int cid = readInt("Coach ID (cid, required existing cid): ", true, null, null);
      int gid = readInt("Game ID (gid, required existing gid): ", true, null, null);

      String sql = "INSERT INTO Coach_In_Game (cid, gid) VALUES (?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, cid);
         ps.setInt(2, gid);
         ps.executeUpdate();
         System.out.println("Success: Coach_In_Game record inserted.");
      }
   }

   private static void insertPlays(Connection conn, String tableName, String idCol) throws SQLException, IOException {
      System.out.println("\n-- Insert into " + tableName + " (Press Enter to skip optional arrays) --");
      int id = readInt("Player ID (" + idCol + ", required existing player ID): ", true, null, null);
      int gid = readInt("Game ID (gid, required existing gid): ", true, null, null);
      String[] plays = readStringArray("List of Plays (optional comma-separated, e.g., Slant Pass, Screen): ");
      String[] stats = readStringArray("List of Stats (optional comma-separated, e.g., 12 yds, 1st Down): ");

      String sql = "INSERT INTO " + tableName + " (" + idCol + ", gid, list_of_plays, list_of_stats) VALUES (?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, id);
         ps.setInt(2, gid);
         setNullableStringArray(conn, ps, 3, plays, "text");
         setNullableStringArray(conn, ps, 4, stats, "text");
         ps.executeUpdate();
         System.out.println("Success: " + tableName + " record inserted.");
      }
   }

   private static void insertAnalyze(Connection conn, String tableName, String idCol) throws SQLException, IOException {
      System.out.println("\n-- Insert into " + tableName + " (Press Enter to skip optional fields) --");
      int stid = readInt("Analyst ID (stid, required existing stid): ", true, null, null);
      int id = readInt("Player ID (" + idCol + ", required existing player ID): ", true, null, null);
      String analysis = readOptionalString("Analysis Notes (optional): ");
      Date date = readDate("Date (required, YYYY-MM-DD): ", true);

      String sql = "INSERT INTO " + tableName + " (stid, " + idCol + ", analysis, date) VALUES (?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, stid);
         ps.setInt(2, id);
         setNullableString(ps, 3, analysis);
         ps.setDate(4, date);
         ps.executeUpdate();
         System.out.println("Success: " + tableName + " record inserted.");
      }
   }

   private static void insertPracticesIn(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Practices_In --");
      int pid = readInt("Player ID (pid, required existing pid): ", true, null, null);
      Date practiceDate = readDate("Date of Practice (required existing Practice date, YYYY-MM-DD): ", true);
      String session = readEnum("Session (required: 'Morning' or 'Afternoon'): ",
                                true, Arrays.asList("morning", "afternoon"));
      boolean didPractice = readBoolean("Did Practice? (required: true/false): ", true);
      String excusedStatus = readEnum("Excused/Unexcused (optional: 'Excused', 'Unexcused', or Enter for NULL): ",
                                      false, Arrays.asList("excused", "unexcused"));

      String sql = "INSERT INTO Practices_In (pid, date_of_practice, morning_afternoon, did_practice, excused_unexcused) " +
                   "VALUES (?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, pid);
         ps.setDate(2, practiceDate);
         ps.setString(3, session);
         ps.setBoolean(4, didPractice);
         setNullableString(ps, 5, excusedStatus);
         ps.executeUpdate();
         System.out.println("Success: Practices_In record inserted.");
      }
   }

   private static void insertManagesRegStaff(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Manages_reg_staff (Press Enter to skip optional fields) --");
      int mid = readInt("Manager ID (mid, required existing mid): ", true, null, null);
      int jib = readInt("Staff ID (jib, required existing jib): ", true, null, null);
      Integer days = readInt("Days per week (optional, 1-7): ", false, 1, 7);
      String[] schedule = readStringArray("Schedule (optional comma-separated, e.g., Mon 9-5, Wed 9-5): ");

      String sql = "INSERT INTO Manages_reg_staff (mid, jib, days, schedule) VALUES (?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, mid);
         ps.setInt(2, jib);
         setNullableInt(ps, 3, days);
         setNullableStringArray(conn, ps, 4, schedule, "varchar");
         ps.executeUpdate();
         System.out.println("Success: Manages_reg_staff record inserted.");
      }
   }

   private static void insertInspects(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Inspects (Press Enter to skip optional fields) --");
      int did = readInt("Doctor ID (did, required existing did): ", true, null, null);
      int pid = readInt("Player ID (pid, required existing pid): ", true, null, null);
      String diagnosis = readOptionalString("Diagnosis (optional): ");
      Integer treatmentLen = readInt("Treatment Length in days (optional, >= 0): ", false, 0, null);
      Date date = readDate("Date (required, YYYY-MM-DD): ", true);

      String sql = "INSERT INTO Inspects (did, pid, diagnosis, treatment_length, date) VALUES (?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, did);
         ps.setInt(2, pid);
         setNullableString(ps, 3, diagnosis);
         setNullableInt(ps, 4, treatmentLen);
         ps.setDate(5, date);
         ps.executeUpdate();
         System.out.println("Success: Inspects record inserted.");
      }
   }

   private static void insertWorksOn(Connection conn) throws SQLException, IOException {
      System.out.println("\n-- Insert into Works_on (Press Enter to skip optional fields) --");
      int tid = readInt("Trainer ID (tid, required existing tid): ", true, null, null);
      int pid = readInt("Player ID (pid, required existing pid): ", true, null, null);
      String condition = readOptionalString("Condition of Player (optional): ");
      Boolean recommends = readBoolean("Recommends Play? (optional: true/false or Enter for NULL): ", false);
      Date date = readDate("Date (required, YYYY-MM-DD): ", true);

      String sql = "INSERT INTO Works_on (tid, pid, condition_of_player, recommends, date) VALUES (?, ?, ?, ?, ?)";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, tid);
         ps.setInt(2, pid);
         setNullableString(ps, 3, condition);
         setNullableBoolean(ps, 4, recommends);
         ps.setDate(5, date);
         ps.executeUpdate();
         System.out.println("Success: Works_on record inserted.");
      }
   }

   // =========================================================================
   // SHARED SCHEMA METADATA FOR ALL 26 TABLES (SEARCH & UPDATE)
   // =========================================================================

   private enum ColType { INT, DOUBLE, STRING, DATE, BOOLEAN, INT_ARRAY, STRING_ARRAY }

   private static class SearchColumn {
      String label;
      String sqlExpr;
      ColType type;
      boolean isPk;

      SearchColumn(String label, String sqlExpr, ColType type, boolean isPk) {
         this.label = label;
         this.sqlExpr = sqlExpr;
         this.type = type;
         this.isPk = isPk;
      }
   }

   private static class SearchTableConfig {
      String rawTableName;
      String tableName;
      String baseSelectFrom;
      String defaultOrderBy;
      List<SearchColumn> columns;

      SearchTableConfig(String rawTableName, String tableName, String baseSelectFrom, String defaultOrderBy, List<SearchColumn> columns) {
         this.rawTableName = rawTableName;
         this.tableName = tableName;
         this.baseSelectFrom = baseSelectFrom;
         this.defaultOrderBy = defaultOrderBy;
         this.columns = columns;
      }

      List<SearchColumn> getPrimaryKeys() {
         List<SearchColumn> pks = new ArrayList<>();
         for (SearchColumn c : columns) {
            if (c.isPk) pks.add(c);
         }
         return pks;
      }
   }

   private static class QueryParam {
      ColType type;
      Object value;

      QueryParam(ColType type, Object value) {
         this.type = type;
         this.value = value;
      }
   }

   private static SearchColumn pk(String label, String sqlExpr, ColType type) {
      return new SearchColumn(label, sqlExpr, type, true);
   }

   private static SearchColumn col(String label, String sqlExpr, ColType type) {
      return new SearchColumn(label, sqlExpr, type, false);
   }

   private static SearchTableConfig getTableConfig(int choice) {
      switch (choice) {
         case 1:
            return new SearchTableConfig(
               "Managers",
               "Managers",
               "SELECT m.* FROM Managers m",
               "m.mid",
               Arrays.asList(
                  pk("mid", "m.mid", ColType.INT),
                  col("fname", "m.fname", ColType.STRING),
                  col("lname", "m.lname", ColType.STRING),
                  col("age", "m.age", ColType.INT),
                  col("salary", "m.salary", ColType.DOUBLE),
                  col("rank", "m.rank", ColType.STRING),
                  col("hire_date", "m.hire_date", ColType.DATE),
                  col("experience", "m.experience", ColType.INT)
               )
            );
         case 2:
            return new SearchTableConfig(
               "Team_Players",
               "Team_Players (joined with Manager & Mentor)",
               "SELECT tp.*, m.fname AS manager_fname, m.lname AS manager_lname, " +
               "mentor.fname AS mentor_fname, mentor.lname AS mentor_lname " +
               "FROM Team_Players tp " +
               "LEFT JOIN Managers m ON tp.mid = m.mid " +
               "LEFT JOIN Team_Players mentor ON tp.mentor_pid = mentor.pid",
               "tp.pid",
               Arrays.asList(
                  pk("pid", "tp.pid", ColType.INT),
                  col("fname", "tp.fname", ColType.STRING),
                  col("lname", "tp.lname", ColType.STRING),
                  col("height", "tp.height", ColType.DOUBLE),
                  col("weight", "tp.weight", ColType.DOUBLE),
                  col("age", "tp.age", ColType.INT),
                  col("salary", "tp.salary", ColType.DOUBLE),
                  col("hire_date", "tp.hire_date", ColType.DATE),
                  col("experience", "tp.experience", ColType.INT),
                  col("health_status", "tp.health_status", ColType.STRING),
                  col("regular_practice_squad", "tp.regular_practice_squad", ColType.STRING),
                  col("jersey_number", "tp.jersey_number", ColType.INT),
                  col("positions", "tp.positions", ColType.STRING),
                  col("mid", "tp.mid", ColType.INT),
                  col("mentor_pid", "tp.mentor_pid", ColType.INT)
               )
            );
         case 3:
            return new SearchTableConfig(
               "Opposing_Players",
               "Opposing_Players",
               "SELECT op.* FROM Opposing_Players op",
               "op.opid",
               Arrays.asList(
                  pk("opid", "op.opid", ColType.INT),
                  col("fname", "op.fname", ColType.STRING),
                  col("lname", "op.lname", ColType.STRING),
                  col("height", "op.height", ColType.DOUBLE),
                  col("weight", "op.weight", ColType.DOUBLE),
                  col("age", "op.age", ColType.INT),
                  col("experience", "op.experience", ColType.INT),
                  col("team", "op.team", ColType.STRING),
                  col("positions", "op.positions", ColType.STRING)
               )
            );
         case 4:
            return new SearchTableConfig(
               "Coaches",
               "Coaches (joined with Manager & Supervisor Coach)",
               "SELECT c.*, m.fname AS manager_fname, m.lname AS manager_lname, " +
               "sup.fname AS supervisor_fname, sup.lname AS supervisor_lname " +
               "FROM Coaches c " +
               "LEFT JOIN Managers m ON c.mid = m.mid " +
               "LEFT JOIN Coaches sup ON c.reports_to_cid = sup.cid",
               "c.cid",
               Arrays.asList(
                  pk("cid", "c.cid", ColType.INT),
                  col("fname", "c.fname", ColType.STRING),
                  col("lname", "c.lname", ColType.STRING),
                  col("salary", "c.salary", ColType.DOUBLE),
                  col("age", "c.age", ColType.INT),
                  col("gender", "c.gender", ColType.STRING),
                  col("hire_date", "c.hire_date", ColType.DATE),
                  col("experience", "c.experience", ColType.INT),
                  col("position", "c.position", ColType.STRING),
                  col("defensive_offensive", "c.defensive_offensive", ColType.STRING),
                  col("mid", "c.mid", ColType.INT),
                  col("reports_to_cid", "c.reports_to_cid", ColType.INT)
               )
            );
         case 5:
            return new SearchTableConfig(
               "Statistical_Team",
               "Statistical_Team",
               "SELECT st.* FROM Statistical_Team st",
               "st.stid",
               Arrays.asList(
                  pk("stid", "st.stid", ColType.INT),
                  col("fname", "st.fname", ColType.STRING),
                  col("lname", "st.lname", ColType.STRING),
                  col("salary", "st.salary", ColType.DOUBLE),
                  col("hire_date", "st.hire_date", ColType.DATE),
                  col("experience", "st.experience", ColType.INT),
                  col("focus", "st.focus", ColType.STRING)
               )
            );
         case 6:
            return new SearchTableConfig(
               "Team_Doctors",
               "Team_Doctors",
               "SELECT td.* FROM Team_Doctors td",
               "td.did",
               Arrays.asList(
                  pk("did", "td.did", ColType.INT),
                  col("fname", "td.fname", ColType.STRING),
                  col("lname", "td.lname", ColType.STRING),
                  col("salary", "td.salary", ColType.DOUBLE),
                  col("age", "td.age", ColType.INT),
                  col("gender", "td.gender", ColType.STRING),
                  col("hire_date", "td.hire_date", ColType.DATE),
                  col("experience", "td.experience", ColType.INT),
                  col("speciality", "td.speciality", ColType.STRING)
               )
            );
         case 7:
            return new SearchTableConfig(
               "Trainers",
               "Trainers",
               "SELECT tr.* FROM Trainers tr",
               "tr.tid",
               Arrays.asList(
                  pk("tid", "tr.tid", ColType.INT),
                  col("fname", "tr.fname", ColType.STRING),
                  col("lname", "tr.lname", ColType.STRING),
                  col("salary", "tr.salary", ColType.DOUBLE),
                  col("age", "tr.age", ColType.INT),
                  col("gender", "tr.gender", ColType.STRING),
                  col("hire_date", "tr.hire_date", ColType.DATE),
                  col("experience", "tr.experience", ColType.INT)
               )
            );
         case 8:
            return new SearchTableConfig(
               "Regular_Staff",
               "Regular_Staff",
               "SELECT rs.* FROM Regular_Staff rs",
               "rs.jib",
               Arrays.asList(
                  pk("jib", "rs.jib", ColType.INT),
                  col("fname", "rs.fname", ColType.STRING),
                  col("lname", "rs.lname", ColType.STRING),
                  col("salary", "rs.salary", ColType.DOUBLE),
                  col("age", "rs.age", ColType.INT),
                  col("experience", "rs.experience", ColType.INT),
                  col("job_title", "rs.job_title", ColType.STRING),
                  col("gender", "rs.gender", ColType.STRING)
               )
            );
         case 9:
            return new SearchTableConfig(
               "Games",
               "Games",
               "SELECT g.* FROM Games g",
               "g.gid",
               Arrays.asList(
                  pk("gid", "g.gid", ColType.INT),
                  col("date_of_game", "g.date_of_game", ColType.DATE),
                  col("home_team", "g.home_team", ColType.STRING),
                  col("away_team", "g.away_team", ColType.STRING),
                  col("play_by_play", "g.play_by_play", ColType.STRING),
                  col("home_team_plays", "g.home_team_plays", ColType.STRING),
                  col("away_team_plays", "g.away_team_plays", ColType.STRING)
               )
            );
         case 10:
            return new SearchTableConfig(
               "Practices",
               "Practices",
               "SELECT p.* FROM Practices p",
               "p.date_of_practice, p.morning_afternoon",
               Arrays.asList(
                  pk("date_of_practice", "p.date_of_practice", ColType.DATE),
                  pk("morning_afternoon", "p.morning_afternoon", ColType.STRING)
               )
            );
         case 11:
         case 12: {
            boolean isHome = (choice == 11);
            String tbl = isHome ? "Offensive_Stats_Home" : "Offensive_Stats_Away";
            String playerTbl = isHome ? "Team_Players" : "Opposing_Players";
            String idCol = isHome ? "pid" : "opid";
            return new SearchTableConfig(
               tbl,
               tbl + " (joined with " + playerTbl + ")",
               "SELECT s.*, p.fname, p.lname, p.positions FROM " + tbl + " s " +
               "JOIN " + playerTbl + " p ON s." + idCol + " = p." + idCol,
               "s." + idCol,
               Arrays.asList(
                  pk(idCol, "s." + idCol, ColType.INT),
                  col("snaps_played", "s.snaps_played", ColType.INT),
                  col("passing_attempts", "s.passing_attempts", ColType.INT),
                  col("completions", "s.completions", ColType.INT),
                  col("passing_yards", "s.passing_yards", ColType.INT),
                  col("rushing_attempts", "s.rushing_attempts", ColType.INT),
                  col("rushing_yards", "s.rushing_yards", ColType.INT),
                  col("targets", "s.targets", ColType.INT),
                  col("catches", "s.catches", ColType.INT),
                  col("receiving_yards", "s.receiving_yards", ColType.INT),
                  col("blocking_attempts", "s.blocking_attempts", ColType.INT),
                  col("sacks_allowed", "s.sacks_allowed", ColType.INT),
                  col("pressures_allowed", "s.pressures_allowed", ColType.INT),
                  col("yards_gained_behind", "s.yards_gained_behind", ColType.DOUBLE),
                  col("fumbles", "s.fumbles", ColType.INT),
                  col("penalties", "s.penalties", ColType.INT)
               )
            );
         }
         case 13:
         case 14: {
            boolean isHome = (choice == 13);
            String tbl = isHome ? "Defensive_Stats_Home" : "Defensive_Stats_Away";
            String playerTbl = isHome ? "Team_Players" : "Opposing_Players";
            String idCol = isHome ? "pid" : "opid";
            return new SearchTableConfig(
               tbl,
               tbl + " (joined with " + playerTbl + ")",
               "SELECT s.*, p.fname, p.lname, p.positions FROM " + tbl + " s " +
               "JOIN " + playerTbl + " p ON s." + idCol + " = p." + idCol,
               "s." + idCol,
               Arrays.asList(
                  pk(idCol, "s." + idCol, ColType.INT),
                  col("snaps_played", "s.snaps_played", ColType.INT),
                  col("tackles", "s.tackles", ColType.INT),
                  col("sacks", "s.sacks", ColType.DOUBLE),
                  col("pressures", "s.pressures", ColType.INT),
                  col("pass_deflections", "s.pass_deflections", ColType.INT),
                  col("interceptions", "s.interceptions", ColType.INT),
                  col("fumbles_forced", "s.fumbles_forced", ColType.INT),
                  col("fumbles_recovered", "s.fumbles_recovered", ColType.INT),
                  col("penalties", "s.penalties", ColType.INT)
               )
            );
         }
         case 15:
         case 16: {
            boolean isHome = (choice == 15);
            String tbl = isHome ? "Special_Teams_Stats_Home" : "Special_Teams_Stats_Away";
            String playerTbl = isHome ? "Team_Players" : "Opposing_Players";
            String idCol = isHome ? "pid" : "opid";
            return new SearchTableConfig(
               tbl,
               tbl + " (joined with " + playerTbl + ")",
               "SELECT s.*, p.fname, p.lname, p.positions FROM " + tbl + " s " +
               "JOIN " + playerTbl + " p ON s." + idCol + " = p." + idCol,
               "s." + idCol,
               Arrays.asList(
                  pk(idCol, "s." + idCol, ColType.INT),
                  col("snaps_played", "s.snaps_played", ColType.INT),
                  col("punt_attempts", "s.punt_attempts", ColType.INT),
                  col("punt_yards", "s.punt_yards", ColType.INT),
                  col("field_goal_attempts", "s.field_goal_attempts", ColType.INT),
                  col("field_goals_made", "s.field_goals_made", ColType.INT),
                  col("field_goal_kick_lengths", "s.field_goal_kick_lengths", ColType.INT_ARRAY),
                  col("extra_point_attempts", "s.extra_point_attempts", ColType.INT),
                  col("extra_points_made", "s.extra_points_made", ColType.INT),
                  col("punts_blocked", "s.punts_blocked", ColType.INT),
                  col("kick_return_yards", "s.kick_return_yards", ColType.INT),
                  col("punt_return_yards", "s.punt_return_yards", ColType.INT),
                  col("penalties", "s.penalties", ColType.INT)
               )
            );
         }
         case 17:
            return new SearchTableConfig(
               "Who_Coaches",
               "Who_Coaches (joined with Coaches & Team_Players)",
               "SELECT wc.*, c.fname AS coach_fname, c.lname AS coach_lname, c.position AS coach_title, " +
               "tp.fname AS player_fname, tp.lname AS player_lname " +
               "FROM Who_Coaches wc " +
               "JOIN Coaches c ON wc.cid = c.cid " +
               "JOIN Team_Players tp ON wc.pid = tp.pid",
               "wc.date DESC, wc.cid, wc.pid",
               Arrays.asList(
                  pk("cid", "wc.cid", ColType.INT),
                  pk("pid", "wc.pid", ColType.INT),
                  col("affiliation", "wc.affiliation", ColType.STRING),
                  col("game_plan", "wc.game_plan", ColType.STRING),
                  pk("date", "wc.date", ColType.DATE)
               )
            );
         case 18:
            return new SearchTableConfig(
               "Coach_In_Game",
               "Coach_In_Game (joined with Coaches & Games)",
               "SELECT cig.*, c.fname AS coach_fname, c.lname AS coach_lname, c.position, " +
               "g.date_of_game, g.home_team, g.away_team " +
               "FROM Coach_In_Game cig " +
               "JOIN Coaches c ON cig.cid = c.cid " +
               "JOIN Games g ON cig.gid = g.gid",
               "cig.gid, cig.cid",
               Arrays.asList(
                  pk("cid", "cig.cid", ColType.INT),
                  pk("gid", "cig.gid", ColType.INT)
               )
            );
         case 19:
            return new SearchTableConfig(
               "Team_Plays",
               "Team_Plays (joined with Team_Players & Games)",
               "SELECT tpl.*, tp.fname, tp.lname, g.date_of_game, g.home_team, g.away_team " +
               "FROM Team_Plays tpl " +
               "JOIN Team_Players tp ON tpl.pid = tp.pid " +
               "JOIN Games g ON tpl.gid = g.gid",
               "tpl.gid, tpl.pid",
               Arrays.asList(
                  pk("pid", "tpl.pid", ColType.INT),
                  pk("gid", "tpl.gid", ColType.INT),
                  col("list_of_plays", "tpl.list_of_plays", ColType.STRING_ARRAY),
                  col("list_of_stats", "tpl.list_of_stats", ColType.STRING_ARRAY)
               )
            );
         case 20:
            return new SearchTableConfig(
               "Opposing_Plays",
               "Opposing_Plays (joined with Opposing_Players & Games)",
               "SELECT opl.*, op.fname, op.lname, op.team, g.date_of_game, g.home_team, g.away_team " +
               "FROM Opposing_Plays opl " +
               "JOIN Opposing_Players op ON opl.opid = op.opid " +
               "JOIN Games g ON opl.gid = g.gid",
               "opl.gid, opl.opid",
               Arrays.asList(
                  pk("opid", "opl.opid", ColType.INT),
                  pk("gid", "opl.gid", ColType.INT),
                  col("list_of_plays", "opl.list_of_plays", ColType.STRING_ARRAY),
                  col("list_of_stats", "opl.list_of_stats", ColType.STRING_ARRAY)
               )
            );
         case 21:
            return new SearchTableConfig(
               "Analyze_Team",
               "Analyze_Team (joined with Statistical_Team & Team_Players)",
               "SELECT at.*, st.fname AS analyst_fname, st.lname AS analyst_lname, " +
               "tp.fname AS player_fname, tp.lname AS player_lname " +
               "FROM Analyze_Team at " +
               "JOIN Statistical_Team st ON at.stid = st.stid " +
               "JOIN Team_Players tp ON at.pid = tp.pid",
               "at.date DESC, at.stid, at.pid",
               Arrays.asList(
                  pk("stid", "at.stid", ColType.INT),
                  pk("pid", "at.pid", ColType.INT),
                  col("analysis", "at.analysis", ColType.STRING),
                  pk("date", "at.date", ColType.DATE)
               )
            );
         case 22:
            return new SearchTableConfig(
               "Analyze_Opposing",
               "Analyze_Opposing (joined with Statistical_Team & Opposing_Players)",
               "SELECT ao.*, st.fname AS analyst_fname, st.lname AS analyst_lname, " +
               "op.fname AS player_fname, op.lname AS player_lname, op.team " +
               "FROM Analyze_Opposing ao " +
               "JOIN Statistical_Team st ON ao.stid = st.stid " +
               "JOIN Opposing_Players op ON ao.opid = op.opid",
               "ao.date DESC, ao.stid, ao.opid",
               Arrays.asList(
                  pk("stid", "ao.stid", ColType.INT),
                  pk("opid", "ao.opid", ColType.INT),
                  col("analysis", "ao.analysis", ColType.STRING),
                  pk("date", "ao.date", ColType.DATE)
               )
            );
         case 23:
            return new SearchTableConfig(
               "Practices_In",
               "Practices_In (joined with Team_Players)",
               "SELECT pi.*, tp.fname, tp.lname, tp.positions " +
               "FROM Practices_In pi " +
               "JOIN Team_Players tp ON pi.pid = tp.pid",
               "pi.date_of_practice DESC, pi.morning_afternoon, pi.pid",
               Arrays.asList(
                  pk("pid", "pi.pid", ColType.INT),
                  pk("date_of_practice", "pi.date_of_practice", ColType.DATE),
                  pk("morning_afternoon", "pi.morning_afternoon", ColType.STRING),
                  col("did_practice", "pi.did_practice", ColType.BOOLEAN),
                  col("excused_unexcused", "pi.excused_unexcused", ColType.STRING)
               )
            );
         case 24:
            return new SearchTableConfig(
               "Manages_reg_staff",
               "Manages_reg_staff (joined with Managers & Regular_Staff)",
               "SELECT mrs.*, m.fname AS manager_fname, m.lname AS manager_lname, " +
               "rs.fname AS staff_fname, rs.lname AS staff_lname, rs.job_title " +
               "FROM Manages_reg_staff mrs " +
               "JOIN Managers m ON mrs.mid = m.mid " +
               "JOIN Regular_Staff rs ON mrs.jib = rs.jib",
               "mrs.mid, mrs.jib",
               Arrays.asList(
                  pk("mid", "mrs.mid", ColType.INT),
                  pk("jib", "mrs.jib", ColType.INT),
                  col("days", "mrs.days", ColType.INT),
                  col("schedule", "mrs.schedule", ColType.STRING_ARRAY)
               )
            );
         case 25:
            return new SearchTableConfig(
               "Inspects",
               "Inspects (joined with Team_Doctors & Team_Players)",
               "SELECT i.*, td.fname AS doctor_fname, td.lname AS doctor_lname, td.speciality, " +
               "tp.fname AS player_fname, tp.lname AS player_lname " +
               "FROM Inspects i " +
               "JOIN Team_Doctors td ON i.did = td.did " +
               "JOIN Team_Players tp ON i.pid = tp.pid",
               "i.date DESC, i.did, i.pid",
               Arrays.asList(
                  pk("did", "i.did", ColType.INT),
                  pk("pid", "i.pid", ColType.INT),
                  col("diagnosis", "i.diagnosis", ColType.STRING),
                  col("treatment_length", "i.treatment_length", ColType.INT),
                  pk("date", "i.date", ColType.DATE)
               )
            );
         case 26:
            return new SearchTableConfig(
               "Works_on",
               "Works_on (joined with Trainers & Team_Players)",
               "SELECT w.*, tr.fname AS trainer_fname, tr.lname AS trainer_lname, " +
               "tp.fname AS player_fname, tp.lname AS player_lname " +
               "FROM Works_on w " +
               "JOIN Trainers tr ON w.tid = tr.tid " +
               "JOIN Team_Players tp ON w.pid = tp.pid",
               "w.date DESC, w.tid, w.pid",
               Arrays.asList(
                  pk("tid", "w.tid", ColType.INT),
                  pk("pid", "w.pid", ColType.INT),
                  col("condition_of_player", "w.condition_of_player", ColType.STRING),
                  col("recommends", "w.recommends", ColType.BOOLEAN),
                  pk("date", "w.date", ColType.DATE)
               )
            );
         default:
            return null;
      }
   }

   private static Object readTypedScalar(String prompt, ColType type, boolean required) throws IOException {
      switch (type) {
         case INT:
            return readInt(prompt, required, null, null);
         case DOUBLE:
            return readDouble(prompt, required, null, false);
         case DATE:
            return readDate(prompt, required);
         case BOOLEAN:
            return readBoolean(prompt, required);
         case STRING:
         default:
            return required ? readRequiredString(prompt) : readOptionalString(prompt);
      }
   }

   private static void bindQueryParams(Connection conn, PreparedStatement ps, List<QueryParam> params) throws SQLException {
      for (int i = 0; i < params.size(); i++) {
         int idx = i + 1;
         QueryParam qp = params.get(i);
         if (qp.value == null) {
            switch (qp.type) {
               case INT:          ps.setNull(idx, Types.INTEGER); break;
               case DOUBLE:       ps.setNull(idx, Types.DOUBLE); break;
               case DATE:         ps.setNull(idx, Types.DATE); break;
               case BOOLEAN:      ps.setNull(idx, Types.BOOLEAN); break;
               case INT_ARRAY:
               case STRING_ARRAY: ps.setNull(idx, Types.ARRAY); break;
               case STRING:
               default:           ps.setNull(idx, Types.VARCHAR); break;
            }
            continue;
         }
         switch (qp.type) {
            case INT:
               ps.setInt(idx, (Integer) qp.value);
               break;
            case DOUBLE:
               ps.setDouble(idx, (Double) qp.value);
               break;
            case DATE:
               ps.setDate(idx, (Date) qp.value);
               break;
            case BOOLEAN:
               ps.setBoolean(idx, (Boolean) qp.value);
               break;
            case INT_ARRAY:
               setNullableIntArray(conn, ps, idx, (Integer[]) qp.value);
               break;
            case STRING_ARRAY:
               setNullableStringArray(conn, ps, idx, (String[]) qp.value, "text");
               break;
            case STRING:
            default:
               ps.setString(idx, (String) qp.value);
               break;
         }
      }
   }

   // =========================================================================
   // QUERY 1: SEARCH & RETRIEVE RECORDS ACROSS ALL 26 TABLES (WITH JOINS)
   // =========================================================================

   public static void Query1(EmbeddedSQL esql) {
      printAllTablesMenu("SEARCH AND RETRIEVE RECORDS");

      int choice = readChoice();
      if (choice == 0) return;

      SearchTableConfig config = getTableConfig(choice);
      if (config == null) {
         System.out.println("Invalid table selection.");
         return;
      }

      Connection conn = esql.getConnection();
      try {
         System.out.println("\nSelected Table: " + config.tableName);
         System.out.println("Search Mode:");
         System.out.println("  1. View all records (no filters)");
         System.out.println("  2. Filter by specific attributes (equality or range)");
         int mode = readInt("Choose mode (1 or 2): ", true, 1, 2);

         List<String> whereClauses = new ArrayList<>();
         List<QueryParam> params = new ArrayList<>();

         if (mode == 2) {
            boolean addMore = true;
            while (addMore) {
               System.out.println("\nAvailable attributes in " + config.tableName + ":");
               for (int i = 0; i < config.columns.size(); i++) {
                  SearchColumn sc = config.columns.get(i);
                  System.out.println("  " + (i + 1) + ". " + sc.label + " (" + sc.type + ")");
               }
               int colIdx = readInt("Select attribute number to filter on: ", true, 1, config.columns.size()) - 1;
               SearchColumn selectedCol = config.columns.get(colIdx);

               if (selectedCol.type == ColType.INT || selectedCol.type == ColType.DOUBLE || selectedCol.type == ColType.DATE) {
                  System.out.println("Filter type for '" + selectedCol.label + "':");
                  System.out.println("  1. Exact match (=)");
                  System.out.println("  2. Range (min and/or max)");
                  int opType = readInt("Choose filter type (1 or 2): ", true, 1, 2);

                  if (opType == 1) {
                     Object val = readTypedScalar("Enter exact value for " + selectedCol.label + ": ", selectedCol.type, true);
                     whereClauses.add(selectedCol.sqlExpr + " = ?");
                     params.add(new QueryParam(selectedCol.type, val));
                  } else {
                     System.out.println("Enter range bounds (press Enter to leave a bound open):");
                     Object minVal = readTypedScalar("  Minimum " + selectedCol.label + " (>=): ", selectedCol.type, false);
                     Object maxVal = readTypedScalar("  Maximum " + selectedCol.label + " (<=): ", selectedCol.type, false);
                     if (minVal == null && maxVal == null) {
                        System.out.println("  [Notice] Both bounds left empty; skipping filter on " + selectedCol.label + ".");
                     } else {
                        if (minVal != null) {
                           whereClauses.add(selectedCol.sqlExpr + " >= ?");
                           params.add(new QueryParam(selectedCol.type, minVal));
                        }
                        if (maxVal != null) {
                           whereClauses.add(selectedCol.sqlExpr + " <= ?");
                           params.add(new QueryParam(selectedCol.type, maxVal));
                        }
                     }
                  }
               } else if (selectedCol.type == ColType.STRING) {
                  System.out.println("Filter type for '" + selectedCol.label + "':");
                  System.out.println("  1. Exact match (=)");
                  System.out.println("  2. Partial / substring match (case-insensitive ILIKE)");
                  int opType = readInt("Choose filter type (1 or 2): ", true, 1, 2);

                  String val = readRequiredString("Enter text value for " + selectedCol.label + ": ");
                  if (opType == 1) {
                     whereClauses.add("LOWER(" + selectedCol.sqlExpr + ") = LOWER(?)");
                     params.add(new QueryParam(ColType.STRING, val));
                  } else {
                     whereClauses.add(selectedCol.sqlExpr + " ILIKE ?");
                     params.add(new QueryParam(ColType.STRING, "%" + val + "%"));
                  }
               } else if (selectedCol.type == ColType.BOOLEAN) {
                  Boolean val = readBoolean("Enter boolean value for " + selectedCol.label + " (true/false): ", true);
                  whereClauses.add(selectedCol.sqlExpr + " = ?");
                  params.add(new QueryParam(ColType.BOOLEAN, val));
               } else if (selectedCol.type == ColType.INT_ARRAY) {
                  Integer elem = readInt("Enter integer element to search inside array " + selectedCol.label + ": ", true, null, null);
                  whereClauses.add("? = ANY(" + selectedCol.sqlExpr + ")");
                  params.add(new QueryParam(ColType.INT, elem));
               } else if (selectedCol.type == ColType.STRING_ARRAY) {
                  String elem = readRequiredString("Enter text element to search inside array " + selectedCol.label + ": ");
                  whereClauses.add("EXISTS (SELECT 1 FROM unnest(" + selectedCol.sqlExpr + ") AS elem WHERE LOWER(elem) = LOWER(?))");
                  params.add(new QueryParam(ColType.STRING, elem));
               }

               addMore = readBoolean("Add another filter condition (AND)? (yes/no): ", true);
            }
         }

         StringBuilder sql = new StringBuilder(config.baseSelectFrom);
         if (!whereClauses.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", whereClauses));
         }
         if (config.defaultOrderBy != null && !config.defaultOrderBy.isEmpty()) {
            sql.append(" ORDER BY ").append(config.defaultOrderBy);
         }

         System.out.println("\nExecuting query...\n");
         try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindQueryParams(conn, ps, params);
            try (ResultSet rs = ps.executeQuery()) {
               int rowCount = printSmartResultSet(rs);
               System.out.println("\ntotal row(s): " + rowCount);
            }
         }
      } catch (SQLException e) {
         System.err.println("\n[Database Error] Search failed (SQLState: " + e.getSQLState() + "):");
         System.err.println("  " + e.getMessage());
      } catch (IOException e) {
         System.err.println("\n[Input Error] Failed reading input: " + e.getMessage());
      }
   }

   // =========================================================================
   // BACKWARD NAVIGATION HELPER FOR UPDATE & DELETE
   // =========================================================================

   private static class BackNavigationException extends Exception {
      BackNavigationException() {
         super("User navigated backward.");
      }
   }

   private static boolean isBackCommand(String val) {
      if (val == null) return false;
      String t = val.trim().toLowerCase();
      return t.equals("backward") || t.equals("back");
   }

   private static String readRequiredStringBack(String prompt) throws IOException, BackNavigationException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isBackCommand(val)) throw new BackNavigationException();
         if (val != null && !val.trim().isEmpty()) {
            return val.trim().toLowerCase();
         }
         System.out.println("  [Error] This field is required and cannot be empty (or type 'backward' to go back).");
      }
   }

   private static String readOptionalStringBack(String prompt) throws IOException, BackNavigationException {
      System.out.print(prompt);
      String val = in.readLine();
      if (isBackCommand(val)) throw new BackNavigationException();
      if (isNullSentinel(val)) {
         return null;
      }
      return val.trim().toLowerCase();
   }

   private static Integer readIntBack(String prompt, boolean required, Integer min, Integer max) throws IOException, BackNavigationException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isBackCommand(val)) throw new BackNavigationException();
         if (isNullSentinel(val)) {
            if (!required) return null;
            System.out.println("  [Error] Integer value is required (or type 'backward' to go back).");
            continue;
         }
         try {
            int parsed = Integer.parseInt(val.trim());
            if (min != null && parsed < min) {
               System.out.println("  [Error] Value must be >= " + min + ".");
               continue;
            }
            if (max != null && parsed > max) {
               System.out.println("  [Error] Value must be <= " + max + ".");
               continue;
            }
            return parsed;
         } catch (NumberFormatException e) {
            System.out.println("  [Error] Invalid integer format (or type 'backward' to go back).");
         }
      }
   }

   private static Double readDoubleBack(String prompt, boolean required, Double min, boolean strictMin) throws IOException, BackNavigationException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isBackCommand(val)) throw new BackNavigationException();
         if (val == null || val.trim().isEmpty()) {
            if (!required) return null;
            System.out.println("  [Error] Numeric value is required (or type 'backward' to go back).");
            continue;
         }
         try {
            double parsed = Double.parseDouble(val.trim());
            if (min != null) {
               if (strictMin && parsed <= min) {
                  System.out.println("  [Error] Value must be > " + min + ".");
                  continue;
               } else if (!strictMin && parsed < min) {
                  System.out.println("  [Error] Value must be >= " + min + ".");
                  continue;
               }
            }
            return parsed;
         } catch (NumberFormatException e) {
            System.out.println("  [Error] Invalid decimal/numeric format (or type 'backward' to go back).");
         }
      }
   }

   private static Boolean readBooleanBack(String prompt, boolean required) throws IOException, BackNavigationException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isBackCommand(val)) throw new BackNavigationException();
         if (val == null || val.trim().isEmpty()) {
            if (!required) return null;
            System.out.println("  [Error] Boolean value is required (true/false or yes/no, or type 'backward' to go back).");
            continue;
         }
         String trimmed = val.trim().toLowerCase();
         if (trimmed.equals("true") || trimmed.equals("t") || trimmed.equals("yes") || trimmed.equals("y") || trimmed.equals("1")) {
            return true;
         }
         if (trimmed.equals("false") || trimmed.equals("f") || trimmed.equals("no") || trimmed.equals("n") || trimmed.equals("0")) {
            return false;
         }
         System.out.println("  [Error] Invalid boolean. Enter true/false or yes/no (or type 'backward' to go back).");
      }
   }

   private static Date readDateBack(String prompt, boolean required) throws IOException, BackNavigationException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isBackCommand(val)) throw new BackNavigationException();
         if (val == null || val.trim().isEmpty()) {
            if (!required) return null;
            System.out.println("  [Error] Date is required (YYYY-MM-DD, or type 'backward' to go back).");
            continue;
         }
         try {
            return Date.valueOf(val.trim());
         } catch (IllegalArgumentException e) {
            System.out.println("  [Error] Invalid date format. Please use YYYY-MM-DD (or type 'backward' to go back).");
         }
      }
   }

   private static String readEnumBack(String prompt, boolean required, List<String> allowedValues) throws IOException, BackNavigationException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isBackCommand(val)) throw new BackNavigationException();
         if (val == null || val.trim().isEmpty()) {
            if (!required) return null;
            System.out.println("  [Error] Selection is required. Allowed: " + allowedValues + " (or type 'backward' to go back).");
            continue;
         }
         String trimmed = val.trim();
         for (String allowed : allowedValues) {
            if (allowed.equalsIgnoreCase(trimmed)) {
               return allowed;
            }
         }
         System.out.println("  [Error] Invalid option. Must be one of: " + allowedValues + " (or type 'backward' to go back).");
      }
   }

   private static Integer[] readIntArrayBack(String prompt) throws IOException, BackNavigationException {
      while (true) {
         System.out.print(prompt);
         String val = in.readLine();
         if (isBackCommand(val)) throw new BackNavigationException();
         if (val == null || val.trim().isEmpty()) {
            return null;
         }
         String[] parts = val.split(",");
         Integer[] result = new Integer[parts.length];
         boolean valid = true;
         for (int i = 0; i < parts.length; i++) {
            try {
               result[i] = Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException e) {
               System.out.println("  [Error] Invalid integer in comma-separated list: '" + parts[i].trim() + "'");
               valid = false;
               break;
            }
         }
         if (valid) return result;
      }
   }

   private static String[] readStringArrayBack(String prompt) throws IOException, BackNavigationException {
      System.out.print(prompt);
      String val = in.readLine();
      if (isBackCommand(val)) throw new BackNavigationException();
      if (val == null || val.trim().isEmpty()) {
         return null;
      }
      String[] parts = val.split(",");
      List<String> cleaned = new ArrayList<>();
      for (String p : parts) {
         if (!p.trim().isEmpty()) {
            cleaned.add(p.trim().toLowerCase());
         }
      }
      return cleaned.isEmpty() ? null : cleaned.toArray(new String[0]);
   }

   private static Object readTypedScalarBack(String prompt, ColType type, boolean required) throws IOException, BackNavigationException {
      switch (type) {
         case INT:
            return readIntBack(prompt, required, null, null);
         case DOUBLE:
            return readDoubleBack(prompt, required, null, false);
         case DATE:
            return readDateBack(prompt, required);
         case BOOLEAN:
            return readBooleanBack(prompt, required);
         case STRING:
         default:
            return required ? readRequiredStringBack(prompt) : readOptionalStringBack(prompt);
      }
   }

   // =========================================================================
   // QUERY 2: UPDATE EXISTING RECORDS IN ANY OF THE 26 TABLES (BEFORE & AFTER)
   // =========================================================================

   private static Object readUpdateValue(String tableName, SearchColumn col) throws IOException, BackNavigationException {
      String colName = col.label;

      // Table- and column-specific domain validation to catch invalid updates early
      if (colName.equals("morning_afternoon")) {
         return readEnumBack("New value for " + colName + " ('Morning' or 'Afternoon', or 'backward'): ",
                             true, Arrays.asList("morning", "afternoon"));
      }
      if (colName.equals("regular_practice_squad")) {
         return readEnumBack("New value for " + colName + " ('Regular' or 'Practice Squad', or 'backward'): ",
                             true, Arrays.asList("regular", "practice squad"));
      }
      if (colName.equals("defensive_offensive")) {
         return readEnumBack("New value for " + colName + " ('Offensive', 'Defensive', 'Special Teams', 'Both', Enter for NULL, or 'backward'): ",
                             false, Arrays.asList("offensive", "defensive", "special teams", "both"));
      }
      if (colName.equals("focus")) {
         return readEnumBack("New value for " + colName + " ('Offensive', 'Defensive', 'Both', or 'backward'): ",
                             true, Arrays.asList("offensive", "defensive", "both"));
      }
      if (colName.equals("excused_unexcused")) {
         return readEnumBack("New value for " + colName + " ('Excused', 'Unexcused', Enter for NULL, or 'backward'): ",
                             false, Arrays.asList("excused", "unexcused"));
      }
      if (colName.equals("jersey_number")) {
         return readIntBack("New value for jersey_number (0-99, Enter for NULL, or 'backward'): ", false, 0, 99);
      }
      if (colName.equals("days")) {
         return readIntBack("New value for days (1-7, Enter for NULL, or 'backward'): ", false, 1, 7);
      }
      if (colName.equals("age")) {
         int minAge = tableName.equals("Regular_Staff") ? 16 : 18;
         return readIntBack("New value for age (>= " + minAge + ", Enter for NULL, or 'backward'): ", false, minAge, null);
      }
      if (colName.equals("height") || colName.equals("weight")) {
         return readDoubleBack("New value for " + colName + " (> 0, Enter for NULL, or 'backward'): ", false, 0.0, true);
      }
      if (colName.equals("salary")) {
         return readDoubleBack("New value for salary (>= 0, Enter for NULL, or 'backward'): ", false, 0.0, false);
      }
      if (colName.equals("experience") || colName.equals("treatment_length")) {
         return readIntBack("New value for " + colName + " (>= 0, Enter for NULL, or 'backward'): ", false, 0, null);
      }
      if (colName.equals("positions")) {
         return readRequiredStringBack("New value for positions (required, e.g., 'QB' or 'WR, KR', or 'backward'): ").toLowerCase();
      }
      if (colName.equals("fname") || colName.equals("lname") || colName.equals("team")
          || colName.equals("position") || colName.equals("job_title")
          || colName.equals("home_team") || colName.equals("away_team")
          || colName.equals("health_status")) {
         return readRequiredStringBack("New value for " + colName + " (required, or 'backward'): ");
      }
      if (colName.equals("mid") && (tableName.equals("Team_Players") || tableName.equals("Coaches"))) {
         return readIntBack("New value for mid (required existing Manager ID, or 'backward'): ", true, null, null);
      }
      if (col.isPk) {
         return readTypedScalarBack("New primary key value for " + colName + " (required, or 'backward'): ", col.type, true);
      }

      // Generic handling for remaining columns (press Enter to set NULL where allowed)
      switch (col.type) {
         case INT:
            return readIntBack("New integer value for " + colName + " (Enter for NULL, or 'backward'): ", false, null, null);
         case DOUBLE:
            return readDoubleBack("New numeric value for " + colName + " (Enter for NULL, or 'backward'): ", false, null, false);
         case DATE:
            return readDateBack("New date for " + colName + " (YYYY-MM-DD, Enter for NULL, or 'backward'): ", false);
         case BOOLEAN:
            return readBooleanBack("New boolean for " + colName + " (true/false, Enter for NULL, or 'backward'): ", false);
         case INT_ARRAY:
            return readIntArrayBack("New comma-separated integers for " + colName + " (Enter for NULL, or 'backward'): ");
         case STRING_ARRAY:
            return readStringArrayBack("New comma-separated items for " + colName + " (Enter for NULL, or 'backward'): ");
         case STRING:
         default:
            return readOptionalStringBack("New text for " + colName + " (Enter for NULL, or 'backward'): ");
      }
   }

   public static void Query2(EmbeddedSQL esql) {
      while (true) {
         printAllTablesMenu("UPDATE EXISTING RECORD (WITH BEFORE & AFTER VIEW)");

         int choice = readChoice();
         if (choice == 0) return;

         SearchTableConfig config = getTableConfig(choice);
         if (config == null) {
            System.out.println("Invalid table selection.");
            continue;
         }

         Connection conn = esql.getConnection();
         try {
            System.out.println("\nSelected Table: " + config.tableName);
            System.out.println("(Type 'backward' at any prompt to go back to the previous step)");

            // Optional quick lookup so user can see existing primary keys
            boolean showCurrent;
            try {
               showCurrent = readBooleanBack("Would you like to view current records in " + config.rawTableName + " first? (yes/no/backward): ", true);
            } catch (BackNavigationException b) {
               System.out.println("Returning to table selection menu...");
               continue;
            }

            if (showCurrent) {
               String listSql = config.baseSelectFrom +
                                (config.defaultOrderBy != null ? " ORDER BY " + config.defaultOrderBy : "");
               try (PreparedStatement listPs = conn.prepareStatement(listSql);
                    ResultSet listRs = listPs.executeQuery()) {
                  printSmartResultSet(listRs);
               }
            }

            // Step 1: Identify target record by Primary Key(s)
            List<SearchColumn> pkCols = config.getPrimaryKeys();
            List<QueryParam> pkParams = new ArrayList<>();
            List<String> selectWhere = new ArrayList<>();
            List<String> updateWhere = new ArrayList<>();

            boolean backToTableMenu = false;
            while (true) {
               pkParams.clear();
               selectWhere.clear();
               updateWhere.clear();

               System.out.println("\nStep 1: Enter the Primary Key value(s) of the record to update (or type 'backward' to go back):");
               try {
                  for (SearchColumn pkCol : pkCols) {
                     Object pkVal = readTypedScalarBack("  " + pkCol.label + " (" + pkCol.type + ", required): ", pkCol.type, true);
                     pkParams.add(new QueryParam(pkCol.type, pkVal));
                     if (pkCol.type == ColType.STRING) {
                        selectWhere.add("LOWER(" + pkCol.sqlExpr + ") = LOWER(?)");
                        updateWhere.add("LOWER(" + pkCol.label + ") = LOWER(?)");
                     } else {
                        selectWhere.add(pkCol.sqlExpr + " = ?");
                        updateWhere.add(pkCol.label + " = ?");
                     }
                  }
               } catch (BackNavigationException b) {
                  System.out.println("Backing out of update... returning to table selection menu.");
                  backToTableMenu = true;
                  break;
               }

               // Step 2: Fetch and display BEFORE state
               String fetchSql = config.baseSelectFrom + " WHERE " + String.join(" AND ", selectWhere);
               System.out.println("\n--- BEFORE UPDATE ---");
               int foundRows;
               try (PreparedStatement beforePs = conn.prepareStatement(fetchSql)) {
                  bindQueryParams(conn, beforePs, pkParams);
                  try (ResultSet beforeRs = beforePs.executeQuery()) {
                     foundRows = printSmartResultSet(beforeRs);
                  }
               }

               if (foundRows == 0) {
                  System.out.println("[Notice] No matching record found with the given primary key(s). Please try again or type 'backward'.");
                  continue;
               }

               // Step 3: Choose columns to modify and validate new values
               try {
                  System.out.println("\nStep 2: Choose attribute(s) to modify (or type 'backward' to re-enter Primary Key):");
                  List<String> setClauses = new ArrayList<>();
                  List<QueryParam> setParams = new ArrayList<>();
                  List<QueryParam> updatedPkParams = new ArrayList<>(pkParams);

                  boolean moreCols = true;
                  while (moreCols) {
                     System.out.println("\nEditable attributes in " + config.rawTableName + ":");
                     for (int i = 0; i < config.columns.size(); i++) {
                        SearchColumn sc = config.columns.get(i);
                        String tag = sc.isPk ? " [PRIMARY KEY]" : "";
                        System.out.println("  " + (i + 1) + ". " + sc.label + " (" + sc.type + ")" + tag);
                     }
                     int colIdx = readIntBack("Select attribute number to update (or 'backward'): ", true, 1, config.columns.size()) - 1;
                     SearchColumn targetCol = config.columns.get(colIdx);

                     Object newVal = readUpdateValue(config.rawTableName, targetCol);
                     setClauses.add(targetCol.label + " = ?");
                     setParams.add(new QueryParam(targetCol.type, newVal));

                     // If user updates a primary key column, track its new value so we can fetch the AFTER row
                     if (targetCol.isPk) {
                        for (int k = 0; k < pkCols.size(); k++) {
                           if (pkCols.get(k).label.equals(targetCol.label)) {
                              updatedPkParams.set(k, new QueryParam(targetCol.type, newVal));
                           }
                        }
                     }

                     moreCols = readBooleanBack("Modify another attribute on this record? (yes/no/backward): ", true);
                  }

                  // Step 4: Execute UPDATE inside a transaction to preserve database integrity
                  String updateSql = "UPDATE " + config.rawTableName +
                                     " SET " + String.join(", ", setClauses) +
                                     " WHERE " + String.join(" AND ", updateWhere);

                  boolean prevAutoCommit = conn.getAutoCommit();
                  conn.setAutoCommit(false);
                  try (PreparedStatement updatePs = conn.prepareStatement(updateSql)) {
                     List<QueryParam> allParams = new ArrayList<>(setParams);
                     allParams.addAll(pkParams);
                     bindQueryParams(conn, updatePs, allParams);

                     int affected = updatePs.executeUpdate();
                     conn.commit();
                     System.out.println("\nSuccess: " + affected + " record(s) updated in " + config.rawTableName + ".");
                  } catch (SQLException sqlEx) {
                     conn.rollback();
                     System.err.println("\n[Database Integrity Error] Update rejected and rolled back (SQLState: " + sqlEx.getSQLState() + "):");
                     System.err.println("  " + sqlEx.getMessage());
                     System.out.println("\n--- RECORD UNCHANGED (ROLLBACK VERIFIED) ---");
                     try (PreparedStatement checkPs = conn.prepareStatement(fetchSql)) {
                        bindQueryParams(conn, checkPs, pkParams);
                        try (ResultSet checkRs = checkPs.executeQuery()) {
                           printSmartResultSet(checkRs);
                        }
                     }
                     return;
                  } finally {
                     conn.setAutoCommit(prevAutoCommit);
                  }

                  // Step 5: Fetch and display AFTER state
                  System.out.println("\n--- AFTER UPDATE ---");
                  try (PreparedStatement afterPs = conn.prepareStatement(fetchSql)) {
                     bindQueryParams(conn, afterPs, updatedPkParams);
                     try (ResultSet afterRs = afterPs.executeQuery()) {
                        printSmartResultSet(afterRs);
                     }
                  }
                  return;

               } catch (BackNavigationException b) {
                  System.out.println("Backing out of attribute edits... returning to Step 1 (Primary Key entry).");
               }
            }

            if (backToTableMenu) {
               continue;
            }

         } catch (SQLException e) {
            System.err.println("\n[Database Error] Operation failed (SQLState: " + e.getSQLState() + "):");
            System.err.println("  " + e.getMessage());
            return;
         } catch (IOException e) {
            System.err.println("\n[Input Error] Failed reading input: " + e.getMessage());
            return;
         }
      }
   }

   // =========================================================================
   // QUERY 3: DELETE RECORDS FROM ANY OF THE 26 TABLES (WITH CASCADE & RULES)
   // =========================================================================

   private static int countRefs(Connection conn, String countSql, int idVal) throws SQLException {
      try (PreparedStatement ps = conn.prepareStatement(countSql)) {
         ps.setInt(1, idVal);
         try (ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
         }
      }
   }

   private static int executeDeleteByIntId(Connection conn, String sql, int idVal) throws SQLException {
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, idVal);
         return ps.executeUpdate();
      }
   }

   // Managers are blocked from deletion when workers/staff still depend on them
   private static List<String> checkManagerDeleteBlockers(Connection conn, int mid) throws SQLException {
      List<String> blockers = new ArrayList<>();
      int players = countRefs(conn, "SELECT COUNT(*) FROM Team_Players WHERE mid = ?", mid);
      int coaches = countRefs(conn, "SELECT COUNT(*) FROM Coaches WHERE mid = ?", mid);
      int staff = countRefs(conn, "SELECT COUNT(*) FROM Manages_reg_staff WHERE mid = ?", mid);

      if (players > 0) {
         blockers.add("Manager (mid=" + mid + ") still oversees " + players + " player(s) in Team_Players. Workers must be assigned to a new manager before this manager can be deleted.");
      }
      if (coaches > 0) {
         blockers.add("Manager (mid=" + mid + ") still oversees " + coaches + " coach(es) in Coaches. Workers must be assigned to a new manager before this manager can be deleted.");
      }
      if (staff > 0) {
         blockers.add("Manager (mid=" + mid + ") still manages " + staff + " regular staff assignment(s) in Manages_reg_staff. Workers must be assigned to a new manager before this manager can be deleted.");
      }
      return blockers;
   }

   // Helper to find the active Head Coach (excluding cidToExclude)
   private static Integer findHeadCoachCid(Connection conn, int cidToExclude) throws SQLException {
      String sql = "SELECT cid FROM Coaches WHERE LOWER(position) = 'head coach' AND cid <> ? ORDER BY cid LIMIT 1";
      try (PreparedStatement ps = conn.prepareStatement(sql)) {
         ps.setInt(1, cidToExclude);
         try (ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
         }
      }
      return null;
   }

   // Helper to find a matching Coordinator based on unit/specialty (defensive_offensive), falling back to any coordinator or Head Coach
   private static Integer findCoordinatorCidForUnit(Connection conn, String unit, int cidToExclude) throws SQLException {
      // 1. Exact unit match on a coordinator
      if (unit != null && !unit.trim().isEmpty()) {
         String exactSql = "SELECT cid FROM Coaches " +
                           "WHERE LOWER(position) LIKE '%coordinator%' " +
                           "AND LOWER(defensive_offensive) = LOWER(?) " +
                           "AND cid <> ? ORDER BY cid LIMIT 1";
         try (PreparedStatement ps = conn.prepareStatement(exactSql)) {
            ps.setString(1, unit.trim());
            ps.setInt(2, cidToExclude);
            try (ResultSet rs = ps.executeQuery()) {
               if (rs.next()) return rs.getInt(1);
            }
         }
         // 2. Coordinator with 'both' unit if exact match wasn't found
         String bothSql = "SELECT cid FROM Coaches " +
                          "WHERE LOWER(position) LIKE '%coordinator%' " +
                          "AND LOWER(defensive_offensive) = 'both' " +
                          "AND cid <> ? ORDER BY cid LIMIT 1";
         try (PreparedStatement ps = conn.prepareStatement(bothSql)) {
            ps.setInt(1, cidToExclude);
            try (ResultSet rs = ps.executeQuery()) {
               if (rs.next()) return rs.getInt(1);
            }
         }
      }
      // 3. Any available coordinator
      String anyCoordSql = "SELECT cid FROM Coaches " +
                           "WHERE LOWER(position) LIKE '%coordinator%' " +
                           "AND cid <> ? ORDER BY cid LIMIT 1";
      try (PreparedStatement ps = conn.prepareStatement(anyCoordSql)) {
         ps.setInt(1, cidToExclude);
         try (ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
         }
      }
      // 4. Fallback to Head Coach if no coordinator exists
      return findHeadCoachCid(conn, cidToExclude);
   }

   // Preview all related records across all tables that will be cascaded/updated when deleting a record
   private static List<String> getCascadeImpactSummary(Connection conn, String tableName, List<QueryParam> pkParams) throws SQLException {
      List<String> impacts = new ArrayList<>();

      if (tableName.equals("Team_Players")) {
         int pid = (Integer) pkParams.get(0).value;
         int mentees = countRefs(conn, "SELECT COUNT(*) FROM Team_Players WHERE mentor_pid = ?", pid);
         int offStats = countRefs(conn, "SELECT COUNT(*) FROM Offensive_Stats_Home WHERE pid = ?", pid);
         int defStats = countRefs(conn, "SELECT COUNT(*) FROM Defensive_Stats_Home WHERE pid = ?", pid);
         int stStats = countRefs(conn, "SELECT COUNT(*) FROM Special_Teams_Stats_Home WHERE pid = ?", pid);
         int whoCoaches = countRefs(conn, "SELECT COUNT(*) FROM Who_Coaches WHERE pid = ?", pid);
         int plays = countRefs(conn, "SELECT COUNT(*) FROM Team_Plays WHERE pid = ?", pid);
         int analyses = countRefs(conn, "SELECT COUNT(*) FROM Analyze_Team WHERE pid = ?", pid);
         int practices = countRefs(conn, "SELECT COUNT(*) FROM Practices_In WHERE pid = ?", pid);
         int inspects = countRefs(conn, "SELECT COUNT(*) FROM Inspects WHERE pid = ?", pid);
         int worksOn = countRefs(conn, "SELECT COUNT(*) FROM Works_on WHERE pid = ?", pid);

         if (mentees > 0) impacts.add("Clear mentor_pid (set to NULL) on " + mentees + " mentee player(s) in Team_Players");
         if (offStats > 0) impacts.add("Delete " + offStats + " record(s) from Offensive_Stats_Home");
         if (defStats > 0) impacts.add("Delete " + defStats + " record(s) from Defensive_Stats_Home");
         if (stStats > 0) impacts.add("Delete " + stStats + " record(s) from Special_Teams_Stats_Home");
         if (whoCoaches > 0) impacts.add("Delete " + whoCoaches + " coaching log(s) from Who_Coaches");
         if (plays > 0) impacts.add("Delete " + plays + " game play log(s) from Team_Plays");
         if (analyses > 0) impacts.add("Delete " + analyses + " statistical report(s) from Analyze_Team");
         if (practices > 0) impacts.add("Delete " + practices + " practice attendance record(s) from Practices_In");
         if (inspects > 0) impacts.add("Delete " + inspects + " medical inspection record(s) from Inspects");
         if (worksOn > 0) impacts.add("Delete " + worksOn + " trainer treatment session(s) from Works_on");

      } else if (tableName.equals("Opposing_Players")) {
         int opid = (Integer) pkParams.get(0).value;
         int offStats = countRefs(conn, "SELECT COUNT(*) FROM Offensive_Stats_Away WHERE opid = ?", opid);
         int defStats = countRefs(conn, "SELECT COUNT(*) FROM Defensive_Stats_Away WHERE opid = ?", opid);
         int stStats = countRefs(conn, "SELECT COUNT(*) FROM Special_Teams_Stats_Away WHERE opid = ?", opid);
         int plays = countRefs(conn, "SELECT COUNT(*) FROM Opposing_Plays WHERE opid = ?", opid);
         int analyses = countRefs(conn, "SELECT COUNT(*) FROM Analyze_Opposing WHERE opid = ?", opid);

         if (offStats > 0) impacts.add("Delete " + offStats + " record(s) from Offensive_Stats_Away");
         if (defStats > 0) impacts.add("Delete " + defStats + " record(s) from Defensive_Stats_Away");
         if (stStats > 0) impacts.add("Delete " + stStats + " record(s) from Special_Teams_Stats_Away");
         if (plays > 0) impacts.add("Delete " + plays + " game play log(s) from Opposing_Plays");
         if (analyses > 0) impacts.add("Delete " + analyses + " scouting report(s) from Analyze_Opposing");

      } else if (tableName.equals("Coaches")) {
         int cid = (Integer) pkParams.get(0).value;
         String deletedPos = "";
         try (PreparedStatement ps = conn.prepareStatement("SELECT LOWER(position) FROM Coaches WHERE cid = ?")) {
            ps.setInt(1, cid);
            try (ResultSet rs = ps.executeQuery()) {
               if (rs.next() && rs.getString(1) != null) deletedPos = rs.getString(1);
            }
         }

         int subordinates = countRefs(conn, "SELECT COUNT(*) FROM Coaches WHERE reports_to_cid = ?", cid);
         if (subordinates > 0) {
            if (deletedPos.equals("head coach")) {
               impacts.add("Set reports_to_cid = NULL on " + subordinates + " subordinate coach(es) (Head Coach deleted)");
            } else if (deletedPos.contains("coordinator")) {
               Integer headCid = findHeadCoachCid(conn, cid);
               if (headCid != null) {
                  impacts.add("Reassign " + subordinates + " subordinate coach(es) to report to the Head Coach (cid=" + headCid + ")");
               } else {
                  impacts.add("Set reports_to_cid = NULL on " + subordinates + " subordinate coach(es) (no Head Coach found)");
               }
            } else {
               // Assistant / position coach deleted: reassign any subordinates to a coordinator matching their specialty
               impacts.add("Reassign " + subordinates + " subordinate coach(es) to a Coordinator matching their unit/specialty (or Head Coach)");
            }
         }

         int whoCoaches = countRefs(conn, "SELECT COUNT(*) FROM Who_Coaches WHERE cid = ?", cid);
         int inGames = countRefs(conn, "SELECT COUNT(*) FROM Coach_In_Game WHERE cid = ?", cid);
         if (whoCoaches > 0) impacts.add("Delete " + whoCoaches + " player coaching log(s) from Who_Coaches");
         if (inGames > 0) impacts.add("Delete " + inGames + " game participation record(s) from Coach_In_Game");

      } else if (tableName.equals("Statistical_Team")) {
         int stid = (Integer) pkParams.get(0).value;
         int teamReports = countRefs(conn, "SELECT COUNT(*) FROM Analyze_Team WHERE stid = ?", stid);
         int oppReports = countRefs(conn, "SELECT COUNT(*) FROM Analyze_Opposing WHERE stid = ?", stid);

         if (teamReports > 0) impacts.add("Delete " + teamReports + " report(s) from Analyze_Team");
         if (oppReports > 0) impacts.add("Delete " + oppReports + " report(s) from Analyze_Opposing");

      } else if (tableName.equals("Team_Doctors")) {
         int did = (Integer) pkParams.get(0).value;
         int inspects = countRefs(conn, "SELECT COUNT(*) FROM Inspects WHERE did = ?", did);
         if (inspects > 0) impacts.add("Delete " + inspects + " medical examination record(s) from Inspects");

      } else if (tableName.equals("Trainers")) {
         int tid = (Integer) pkParams.get(0).value;
         int worksOn = countRefs(conn, "SELECT COUNT(*) FROM Works_on WHERE tid = ?", tid);
         if (worksOn > 0) impacts.add("Delete " + worksOn + " trainer session record(s) from Works_on");

      } else if (tableName.equals("Regular_Staff")) {
         int jib = (Integer) pkParams.get(0).value;
         int assignments = countRefs(conn, "SELECT COUNT(*) FROM Manages_reg_staff WHERE jib = ?", jib);
         if (assignments > 0) impacts.add("Delete " + assignments + " managerial schedule assignment(s) from Manages_reg_staff");

      } else if (tableName.equals("Games")) {
         int gid = (Integer) pkParams.get(0).value;
         int coachGames = countRefs(conn, "SELECT COUNT(*) FROM Coach_In_Game WHERE gid = ?", gid);
         int teamPlays = countRefs(conn, "SELECT COUNT(*) FROM Team_Plays WHERE gid = ?", gid);
         int oppPlays = countRefs(conn, "SELECT COUNT(*) FROM Opposing_Plays WHERE gid = ?", gid);

         if (coachGames > 0) impacts.add("Delete " + coachGames + " coach participation record(s) from Coach_In_Game");
         if (teamPlays > 0) impacts.add("Delete " + teamPlays + " home player play log(s) from Team_Plays");
         if (oppPlays > 0) impacts.add("Delete " + oppPlays + " opposing player play log(s) from Opposing_Plays");

      } else if (tableName.equals("Practices")) {
         Date practiceDate = (Date) pkParams.get(0).value;
         String session = (String) pkParams.get(1).value;
         try (PreparedStatement ps = conn.prepareStatement(
               "SELECT COUNT(*) FROM Practices_In WHERE date_of_practice = ? AND LOWER(morning_afternoon) = LOWER(?)")) {
            ps.setDate(1, practiceDate);
            ps.setString(2, session);
            try (ResultSet rs = ps.executeQuery()) {
               if (rs.next() && rs.getInt(1) > 0) {
                  impacts.add("Delete " + rs.getInt(1) + " player attendance record(s) from Practices_In");
               }
            }
         }
      }

      return impacts;
   }

   // Perform cascading cleanup across all related tables before deleting the target row
   private static void performCascadingCleanup(Connection conn, String tableName, List<QueryParam> pkParams) throws SQLException {
      if (tableName.equals("Team_Players")) {
         int pid = (Integer) pkParams.get(0).value;
         executeDeleteByIntId(conn, "UPDATE Team_Players SET mentor_pid = NULL WHERE mentor_pid = ?", pid);
         executeDeleteByIntId(conn, "DELETE FROM Offensive_Stats_Home WHERE pid = ?", pid);
         executeDeleteByIntId(conn, "DELETE FROM Defensive_Stats_Home WHERE pid = ?", pid);
         executeDeleteByIntId(conn, "DELETE FROM Special_Teams_Stats_Home WHERE pid = ?", pid);
         executeDeleteByIntId(conn, "DELETE FROM Who_Coaches WHERE pid = ?", pid);
         executeDeleteByIntId(conn, "DELETE FROM Team_Plays WHERE pid = ?", pid);
         executeDeleteByIntId(conn, "DELETE FROM Analyze_Team WHERE pid = ?", pid);
         executeDeleteByIntId(conn, "DELETE FROM Practices_In WHERE pid = ?", pid);
         executeDeleteByIntId(conn, "DELETE FROM Inspects WHERE pid = ?", pid);
         executeDeleteByIntId(conn, "DELETE FROM Works_on WHERE pid = ?", pid);

      } else if (tableName.equals("Opposing_Players")) {
         int opid = (Integer) pkParams.get(0).value;
         executeDeleteByIntId(conn, "DELETE FROM Offensive_Stats_Away WHERE opid = ?", opid);
         executeDeleteByIntId(conn, "DELETE FROM Defensive_Stats_Away WHERE opid = ?", opid);
         executeDeleteByIntId(conn, "DELETE FROM Special_Teams_Stats_Away WHERE opid = ?", opid);
         executeDeleteByIntId(conn, "DELETE FROM Opposing_Plays WHERE opid = ?", opid);
         executeDeleteByIntId(conn, "DELETE FROM Analyze_Opposing WHERE opid = ?", opid);

      } else if (tableName.equals("Coaches")) {
         int cid = (Integer) pkParams.get(0).value;
         String deletedPos = "";
         try (PreparedStatement ps = conn.prepareStatement("SELECT LOWER(position) FROM Coaches WHERE cid = ?")) {
            ps.setInt(1, cid);
            try (ResultSet rs = ps.executeQuery()) {
               if (rs.next() && rs.getString(1) != null) deletedPos = rs.getString(1);
            }
         }

         if (deletedPos.equals("head coach")) {
            // Rule 1: Deleting Head Coach -> set subordinates' reports_to_cid to NULL
            executeDeleteByIntId(conn, "UPDATE Coaches SET reports_to_cid = NULL WHERE reports_to_cid = ?", cid);
         } else if (deletedPos.contains("coordinator")) {
            // Rule 3: Deleting Coordinator -> reassign everyone reporting to them to the Head Coach
            Integer headCid = findHeadCoachCid(conn, cid);
            try (PreparedStatement upd = conn.prepareStatement("UPDATE Coaches SET reports_to_cid = ? WHERE reports_to_cid = ?")) {
               setNullableInt(upd, 1, headCid);
               upd.setInt(2, cid);
               upd.executeUpdate();
            }
         } else {
            // Rule 2: Deleting Assistant / Position Coach -> reassign subordinates to a Coordinator matching their specialty
            List<Integer> subCids = new ArrayList<>();
            List<String> subUnits = new ArrayList<>();
            try (PreparedStatement subPs = conn.prepareStatement("SELECT cid, defensive_offensive FROM Coaches WHERE reports_to_cid = ?")) {
               subPs.setInt(1, cid);
               try (ResultSet subRs = subPs.executeQuery()) {
                  while (subRs.next()) {
                     subCids.add(subRs.getInt(1));
                     subUnits.add(subRs.getString(2));
                  }
               }
            }
            for (int i = 0; i < subCids.size(); i++) {
               int subCid = subCids.get(i);
               String subUnit = subUnits.get(i);
               Integer targetCoordCid = findCoordinatorCidForUnit(conn, subUnit, cid);
               if (targetCoordCid != null && targetCoordCid == subCid) {
                  targetCoordCid = findHeadCoachCid(conn, cid);
               }
               try (PreparedStatement upd = conn.prepareStatement("UPDATE Coaches SET reports_to_cid = ? WHERE cid = ?")) {
                  setNullableInt(upd, 1, targetCoordCid);
                  upd.setInt(2, subCid);
                  upd.executeUpdate();
               }
            }
         }

         executeDeleteByIntId(conn, "DELETE FROM Who_Coaches WHERE cid = ?", cid);
         executeDeleteByIntId(conn, "DELETE FROM Coach_In_Game WHERE cid = ?", cid);

      } else if (tableName.equals("Statistical_Team")) {
         int stid = (Integer) pkParams.get(0).value;
         executeDeleteByIntId(conn, "DELETE FROM Analyze_Team WHERE stid = ?", stid);
         executeDeleteByIntId(conn, "DELETE FROM Analyze_Opposing WHERE stid = ?", stid);

      } else if (tableName.equals("Team_Doctors")) {
         int did = (Integer) pkParams.get(0).value;
         executeDeleteByIntId(conn, "DELETE FROM Inspects WHERE did = ?", did);

      } else if (tableName.equals("Trainers")) {
         int tid = (Integer) pkParams.get(0).value;
         executeDeleteByIntId(conn, "DELETE FROM Works_on WHERE tid = ?", tid);

      } else if (tableName.equals("Regular_Staff")) {
         int jib = (Integer) pkParams.get(0).value;
         executeDeleteByIntId(conn, "DELETE FROM Manages_reg_staff WHERE jib = ?", jib);

      } else if (tableName.equals("Games")) {
         int gid = (Integer) pkParams.get(0).value;
         executeDeleteByIntId(conn, "DELETE FROM Coach_In_Game WHERE gid = ?", gid);
         executeDeleteByIntId(conn, "DELETE FROM Team_Plays WHERE gid = ?", gid);
         executeDeleteByIntId(conn, "DELETE FROM Opposing_Plays WHERE gid = ?", gid);

      } else if (tableName.equals("Practices")) {
         Date practiceDate = (Date) pkParams.get(0).value;
         String session = (String) pkParams.get(1).value;
         try (PreparedStatement ps = conn.prepareStatement(
               "DELETE FROM Practices_In WHERE date_of_practice = ? AND LOWER(morning_afternoon) = LOWER(?)")) {
            ps.setDate(1, practiceDate);
            ps.setString(2, session);
            ps.executeUpdate();
         }
      }
   }

   public static void Query3(EmbeddedSQL esql) {
      while (true) {
         printAllTablesMenu("DELETE RECORD FROM TABLE");

         int choice = readChoice();
         if (choice == 0) return;

         SearchTableConfig config = getTableConfig(choice);
         if (config == null) {
            System.out.println("Invalid table selection.");
            continue;
         }

         Connection conn = esql.getConnection();
         try {
            System.out.println("\nSelected Table: " + config.tableName);
            System.out.println("(Type 'backward' at any prompt to go back to the previous step)");

            // Optional quick lookup so user can see existing records and primary keys
            boolean showCurrent;
            try {
               showCurrent = readBooleanBack("Would you like to view current records in " + config.rawTableName + " first? (yes/no/backward): ", true);
            } catch (BackNavigationException b) {
               System.out.println("Returning to table selection menu...");
               continue;
            }

            if (showCurrent) {
               String listSql = config.baseSelectFrom +
                                (config.defaultOrderBy != null ? " ORDER BY " + config.defaultOrderBy : "");
               try (PreparedStatement listPs = conn.prepareStatement(listSql);
                    ResultSet listRs = listPs.executeQuery()) {
                  printSmartResultSet(listRs);
               }
            }

            // Step 1: Identify target record by Primary Key(s)
            List<SearchColumn> pkCols = config.getPrimaryKeys();
            List<QueryParam> pkParams = new ArrayList<>();
            List<String> selectWhere = new ArrayList<>();
            List<String> deleteWhere = new ArrayList<>();

            boolean backToTableMenu = false;
            while (true) {
               pkParams.clear();
               selectWhere.clear();
               deleteWhere.clear();

               System.out.println("\nStep 1: Enter the Primary Key value(s) of the record to delete (or type 'backward' to go back):");
               try {
                  for (SearchColumn pkCol : pkCols) {
                     Object pkVal = readTypedScalarBack("  " + pkCol.label + " (" + pkCol.type + ", required): ", pkCol.type, true);
                     pkParams.add(new QueryParam(pkCol.type, pkVal));
                     if (pkCol.type == ColType.STRING) {
                        selectWhere.add("LOWER(" + pkCol.sqlExpr + ") = LOWER(?)");
                        deleteWhere.add("LOWER(" + pkCol.label + ") = LOWER(?)");
                     } else {
                        selectWhere.add(pkCol.sqlExpr + " = ?");
                        deleteWhere.add(pkCol.label + " = ?");
                     }
                  }
               } catch (BackNavigationException b) {
                  System.out.println("Backing out of delete... returning to table selection menu.");
                  backToTableMenu = true;
                  break;
               }

               // Step 2: Fetch and display target record before deletion
               String fetchSql = config.baseSelectFrom + " WHERE " + String.join(" AND ", selectWhere);
               System.out.println("\n--- TARGET RECORD TO DELETE ---");
               int foundRows;
               try (PreparedStatement beforePs = conn.prepareStatement(fetchSql)) {
                  bindQueryParams(conn, beforePs, pkParams);
                  try (ResultSet beforeRs = beforePs.executeQuery()) {
                     foundRows = printSmartResultSet(beforeRs);
                  }
               }

               if (foundRows == 0) {
                  System.out.println("[Notice] No matching record found with the given primary key(s). Please try again or type 'backward'.");
                  continue;
               }

               // Step 3: Enforce hierarchy reassignment rules (Managers cannot be deleted while overseeing workers)
               if (config.rawTableName.equals("Managers")) {
                  int mid = (Integer) pkParams.get(0).value;
                  List<String> blockers = checkManagerDeleteBlockers(conn, mid);
                  if (!blockers.isEmpty()) {
                     System.out.println("\n[Deletion Blocked] Workers must be assigned to a new manager before the old manager can be deleted:");
                     for (int i = 0; i < blockers.size(); i++) {
                        System.out.println("  " + (i + 1) + ". " + blockers.get(i));
                     }
                     System.out.println("No changes were made to the database.");
                     return;
                  }
               }

               // Step 4: Preview cascading deletions across all related tables and ask for confirmation
               List<String> cascadeImpacts = getCascadeImpactSummary(conn, config.rawTableName, pkParams);
               if (!cascadeImpacts.isEmpty()) {
                  System.out.println("\n[Cascading Delete Notice] Deleting this record will automatically cascade to all related records:");
                  for (String impact : cascadeImpacts) {
                     System.out.println("  - " + impact);
                  }
               }

               boolean confirm;
               try {
                  confirm = readBooleanBack("\nAre you sure you want to permanently delete this record" +
                                            (cascadeImpacts.isEmpty() ? "" : " and all related records") +
                                            "? (yes/no, or 'backward' to re-enter Primary Key): ", true);
               } catch (BackNavigationException b) {
                  System.out.println("Backing out of confirmation... returning to Step 1 (Primary Key entry).");
                  continue;
               }

               if (!confirm) {
                  System.out.println("Deletion cancelled by user. No changes were made.");
                  return;
               }

               // Step 5: Execute cascading cleanup + target DELETE atomically inside a single transaction
               String deleteSql = "DELETE FROM " + config.rawTableName + " WHERE " + String.join(" AND ", deleteWhere);
               boolean prevAutoCommit = conn.getAutoCommit();
               conn.setAutoCommit(false);
               try {
                  performCascadingCleanup(conn, config.rawTableName, pkParams);
                  try (PreparedStatement deletePs = conn.prepareStatement(deleteSql)) {
                     bindQueryParams(conn, deletePs, pkParams);
                     int affected = deletePs.executeUpdate();
                     conn.commit();
                     System.out.println("\nSuccess: " + affected + " record(s) permanently deleted from " + config.rawTableName +
                                        (cascadeImpacts.isEmpty() ? "." : " (along with all related records across linked tables)."));
                  }
               } catch (SQLException sqlEx) {
                  conn.rollback();
                  System.err.println("\n[Deletion Restricted] Database rejected the deletion and rolled back (SQLState: " + sqlEx.getSQLState() + "):");
                  if ("23503".equals(sqlEx.getSQLState())) {
                     System.err.println("  Foreign Key Constraint Violation: Workers/records still reference this record.");
                  } else if ("P0001".equals(sqlEx.getSQLState())) {
                     System.err.println("  Business Rule Trigger Violation: Deleting this record violates a franchise integrity rule.");
                  }
                  System.err.println("  Details: " + sqlEx.getMessage());
               } finally {
                  conn.setAutoCommit(prevAutoCommit);
               }
               return;
            }

            if (backToTableMenu) {
               continue;
            }

         } catch (SQLException e) {
            System.err.println("\n[Database Error] Delete operation failed (SQLState: " + e.getSQLState() + "):");
            System.err.println("  " + e.getMessage());
            return;
         } catch (IOException e) {
            System.err.println("\n[Input Error] Failed reading input: " + e.getMessage());
            return;
         }
      }
   }

   // =========================================================================
   // QUERY 4: INJURED PLAYERS, TEAM DOCTORS & TRAINERS MEDICAL REPORT
   // =========================================================================

   public static void Query4(EmbeddedSQL esql){
      try{
         System.out.println("\n--- INJURED PLAYERS, TEAM DOCTORS & TRAINERS REPORT ---\n");

         String query =
            "SELECT " +
            "   tp.pid AS player_id, " +
            "   INITCAP(tp.fname || ' ' || tp.lname) AS player_name, " +
            "   COALESCE('#' || CAST(tp.jersey_number AS VARCHAR), 'N/A') AS jersey_number, " +
            "   UPPER(tp.positions) AS positions, " +
            "   INITCAP(tp.regular_practice_squad) AS roster_tier, " +
            "   UPPER(tp.health_status) AS health_status, " +
            "   COALESCE(CAST(td.did AS VARCHAR), 'N/A') AS doctor_id, " +
            "   COALESCE(INITCAP(td.fname || ' ' || td.lname), 'Unassigned') AS assigned_doctor, " +
            "   COALESCE(INITCAP(td.speciality), 'N/A') AS doctor_speciality, " +
            "   COALESCE(i.diagnosis, 'No active diagnosis') AS diagnosis, " +
            "   COALESCE(CAST(i.treatment_length AS VARCHAR) || ' days', 'N/A') AS treatment_length, " +
            "   COALESCE(CAST(i.date AS VARCHAR), 'N/A') AS inspection_date, " +
            "   COALESCE(CAST(tr.tid AS VARCHAR), 'N/A') AS trainer_id, " +
            "   COALESCE(INITCAP(tr.fname || ' ' || tr.lname), 'Unassigned') AS assigned_trainer, " +
            "   COALESCE(w.condition_of_player, 'No rehab notes') AS trainer_condition_notes, " +
            "   CASE " +
            "      WHEN w.recommends IS TRUE THEN 'YES (Cleared to Play)' " +
            "      WHEN w.recommends IS FALSE THEN 'NO (Held Out)' " +
            "      ELSE 'Pending' " +
            "   END AS cleared_to_play, " +
            "   COALESCE(CAST(w.date AS VARCHAR), 'N/A') AS rehab_session_date " +
            "FROM Team_Players tp " +
            "LEFT JOIN Inspects i ON tp.pid = i.pid " +
            "LEFT JOIN Team_Doctors td ON i.did = td.did " +
            "LEFT JOIN Works_on w ON tp.pid = w.pid " +
            "LEFT JOIN Trainers tr ON w.tid = tr.tid " +
            "WHERE LOWER(tp.health_status) <> 'healthy' " +
            "ORDER BY tp.pid ASC, i.date DESC, w.date DESC;";

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            int rowCount = printDetailedResultSet(rs);
            System.out.println("\ntotal row(s): " + rowCount);
         }
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }

   // =========================================================================
   // QUERY 5: UNEXCUSED PRACTICE ABSENCES (NOT EXISTS + AGGREGATE ANALYTICS)
   // =========================================================================

   private static void printWrappedPlayerGroup(String header, String commaSeparatedPlayers) {
      if (commaSeparatedPlayers == null || commaSeparatedPlayers.trim().isEmpty()) {
         System.out.println("  " + header + " (0 players): None");
         return;
      }
      // Strip redundant "(10)" / "(0)" suffixes since the count is already in the section header
      String[] rawItems = commaSeparatedPlayers.split(", ");
      List<String> names = new ArrayList<>();
      for (String item : rawItems) {
         names.add(item.replaceAll("\\s*\\(\\d+\\)$", "").trim());
      }
      System.out.println("  " + header + " — " + names.size() + " player(s):");
      int perLine = 4;
      for (int i = 0; i < names.size(); i += perLine) {
         StringBuilder line = new StringBuilder("    ");
         int end = Math.min(i + perLine, names.size());
         for (int j = i; j < end; j++) {
            line.append(String.format("%-20s", names.get(j)));
         }
         System.out.println(line.toString().replaceAll("\\s+$", ""));
      }
   }

   public static void Query5(EmbeddedSQL esql){
      try{
         System.out.println("\n========================================================================================");
         System.out.println("               UNEXCUSED PRACTICE ABSENCES ANALYTICS & PLAYER BREAKDOWN");
         System.out.println("========================================================================================\n");

         // Counts unexcused practice absences per player from two sources:
         // 1) Explicit unexcused absences logged in Practices_In (did_practice = FALSE AND LOWER(excused_unexcused) = 'unexcused')
         // 2) Unlogged practice sessions (NOT EXISTS in Practices_In for a scheduled Practice composite key)
         //    for healthy players (LOWER(health_status) = 'healthy').
         // Computes MAX, MIN, AVG, and SUM across all players in one unified query.
         String query =
            "WITH PlayerAbsences AS ( " +
            "   SELECT " +
            "      tp.pid, " +
            "      INITCAP(tp.fname || ' ' || tp.lname) AS player_name, " +
            "      COALESCE('#' || CAST(tp.jersey_number AS VARCHAR), 'N/A') AS jersey_number, " +
            "      UPPER(tp.positions) AS positions, " +
            "      INITCAP(tp.regular_practice_squad) AS roster_tier, " +
            "      INITCAP(tp.health_status) AS health_status, " +
            "      ( " +
            "         SELECT COUNT(*) " +
            "         FROM Practices_In pi " +
            "         WHERE pi.pid = tp.pid " +
            "           AND pi.did_practice = FALSE " +
            "           AND LOWER(COALESCE(pi.excused_unexcused, 'unexcused')) = 'unexcused' " +
            "      ) + ( " +
            "         SELECT COUNT(*) " +
            "         FROM Practices pr " +
            "         WHERE LOWER(tp.health_status) = 'healthy' " +
            "           AND NOT EXISTS ( " +
            "              SELECT 1 " +
            "              FROM Practices_In pi2 " +
            "              WHERE pi2.pid = tp.pid " +
            "                AND pi2.date_of_practice = pr.date_of_practice " +
            "                AND LOWER(pi2.morning_afternoon) = LOWER(pr.morning_afternoon) " +
            "           ) " +
            "      ) AS unexcused_absences " +
            "   FROM Team_Players tp " +
            "), " +
            "AggregateSummary AS ( " +
            "   SELECT " +
            "      MAX(unexcused_absences) AS max_absences, " +
            "      MIN(unexcused_absences) AS min_absences, " +
            "      ROUND(AVG(unexcused_absences), 2) AS avg_absences_per_player, " +
            "      SUM(unexcused_absences) AS total_unexcused_absences, " +
            "      ( " +
            "         SELECT STRING_AGG(player_name || ' (' || unexcused_absences || ')', ', ' ORDER BY pid) " +
            "         FROM PlayerAbsences " +
            "         WHERE unexcused_absences = (SELECT MAX(unexcused_absences) FROM PlayerAbsences) " +
            "      ) AS most_absences_players, " +
            "      ( " +
            "         SELECT STRING_AGG(player_name || ' (' || unexcused_absences || ')', ', ' ORDER BY pid) " +
            "         FROM PlayerAbsences " +
            "         WHERE unexcused_absences = (SELECT MIN(unexcused_absences) FROM PlayerAbsences) " +
            "      ) AS least_absences_players " +
            "   FROM PlayerAbsences " +
            ") " +
            "SELECT " +
            "   1 AS section_order, " +
            "   0 AS sort_absences, " +
            "   0 AS sort_pid, " +
            "   ags.most_absences_players, " +
            "   ags.least_absences_players, " +
            "   CAST(ags.max_absences AS VARCHAR) AS max_absences, " +
            "   CAST(ags.min_absences AS VARCHAR) AS min_absences, " +
            "   CAST(ags.avg_absences_per_player AS VARCHAR) AS avg_absences_per_player, " +
            "   CAST(ags.total_unexcused_absences AS VARCHAR) AS total_unexcused_absences, " +
            "   NULL AS pid, " +
            "   NULL AS player_name, " +
            "   NULL AS jersey_number, " +
            "   NULL AS positions, " +
            "   NULL AS roster_tier, " +
            "   NULL AS health_status, " +
            "   NULL AS unexcused_absences " +
            "FROM AggregateSummary ags " +
            "UNION ALL " +
            "SELECT " +
            "   2 AS section_order, " +
            "   pa.unexcused_absences AS sort_absences, " +
            "   pa.pid AS sort_pid, " +
            "   NULL AS most_absences_players, " +
            "   NULL AS least_absences_players, " +
            "   NULL AS max_absences, " +
            "   NULL AS min_absences, " +
            "   NULL AS avg_absences_per_player, " +
            "   NULL AS total_unexcused_absences, " +
            "   CAST(pa.pid AS VARCHAR) AS pid, " +
            "   pa.player_name, " +
            "   pa.jersey_number, " +
            "   pa.positions, " +
            "   pa.roster_tier, " +
            "   pa.health_status, " +
            "   CAST(pa.unexcused_absences AS VARCHAR) AS unexcused_absences " +
            "FROM PlayerAbsences pa " +
            "ORDER BY section_order ASC, sort_absences DESC, sort_pid ASC;";

         String mostPlayers = "N/A";
         String leastPlayers = "N/A";
         String maxAbs = "0";
         String minAbs = "0";
         String avgAbs = "0.00";
         String totalAbs = "0";
         List<String[]> playerRows = new ArrayList<>();

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) {
               int section = rs.getInt("section_order");
               if (section == 1) {
                  mostPlayers = rs.getString("most_absences_players");
                  leastPlayers = rs.getString("least_absences_players");
                  maxAbs = rs.getString("max_absences");
                  minAbs = rs.getString("min_absences");
                  avgAbs = rs.getString("avg_absences_per_player");
                  totalAbs = rs.getString("total_unexcused_absences");
               } else {
                  playerRows.add(new String[] {
                     rs.getString("pid"),
                     rs.getString("player_name"),
                     rs.getString("jersey_number"),
                     rs.getString("positions"),
                     rs.getString("roster_tier"),
                     rs.getString("health_status"),
                     rs.getString("unexcused_absences")
                  });
               }
            }
         }

         System.out.println("[1] UNEXCUSED ABSENCES AGGREGATE SUMMARY (MAX, MIN, AVG, SUM)");
         System.out.println("================================================================================");
         System.out.printf("  %-30s : %s%n", "Total Unexcused Absences (SUM)", totalAbs);
         System.out.printf("  %-30s : %s%n", "Avg Absences Per Player (AVG)", avgAbs);
         System.out.printf("  %-30s : %s%n", "Most Unexcused Absences (MAX)", maxAbs);
         System.out.printf("  %-30s : %s%n", "Least Unexcused Absences (MIN)", minAbs);
         System.out.println("--------------------------------------------------------------------------------");
         printWrappedPlayerGroup("Players with MAX (" + maxAbs + ")", mostPlayers);
         System.out.println();
         printWrappedPlayerGroup("Players with MIN (" + minAbs + ")", leastPlayers);
         System.out.println("================================================================================\n");

         System.out.println("[2] ALL PLAYERS & UNEXCUSED ABSENCE COUNTS (SORTED HIGHEST TO LOWEST)");
         printFormattedAsciiTable(
            new String[] {"PID", "Player Name", "Jersey", "Positions", "Roster Tier", "Health Status", "Unexcused Absences"},
            playerRows
         );

         System.out.println("\ntotal player(s) evaluated: " + playerRows.size());
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }

   private static String expandDayName(String abbrev) {
      if (abbrev == null) return "Other";
      switch (abbrev.trim().toUpperCase()) {
         case "MON": return "MONDAY";
         case "TUE": return "TUESDAY";
         case "WED": return "WEDNESDAY";
         case "THU": return "THURSDAY";
         case "FRI": return "FRIDAY";
         case "SAT": return "SATURDAY";
         case "SUN": return "SUNDAY (GAME DAY)";
         default:    return abbrev.trim().toUpperCase();
      }
   }

   public static void Query6(EmbeddedSQL esql){
      try{
         System.out.println("\n==========================================================================================================");
         System.out.println("                    STADIUM OPERATIONS STAFFING BREAKDOWN & SHIFT COVERAGE REPORT");
         System.out.println("==========================================================================================================\n");

         // Joins Managers, Manages_reg_staff, and Regular_Staff using subqueries to:
         //   1) Count distinct staff, supervising managers, and average weekly days per job_title,
         //      comparing each role's count against the subquery average headcount across all roles.
         //   2) Expand schedule shifts from Manages_reg_staff (handling NULL/empty schedules safely),
         //      ordered chronologically by Day of Week (Mon -> Sun) and Start Time, and compare each
         //      shift's staff coverage against the subquery average shift coverage.
         String query =
            "WITH RoleCounts AS ( " +
            "   SELECT " +
            "      INITCAP(rs.job_title) AS job_title, " +
            "      COUNT(DISTINCT rs.jib) AS staff_count, " +
            "      COUNT(DISTINCT m.mid) AS manager_count, " +
            "      COALESCE(ROUND(AVG(mrs.days), 1), 0.0) AS avg_days_per_week, " +
            "      COALESCE(STRING_AGG(DISTINCT INITCAP(m.fname || ' ' || m.lname), ', '), 'Unassigned') AS supervising_managers " +
            "   FROM Regular_Staff rs " +
            "   JOIN Manages_reg_staff mrs ON rs.jib = mrs.jib " +
            "   JOIN Managers m ON mrs.mid = m.mid " +
            "   GROUP BY INITCAP(rs.job_title) " +
            "), " +
            "ShiftAssignments AS ( " +
            "   SELECT " +
            "      rs.jib, " +
            "      INITCAP(rs.job_title) AS job_title, " +
            "      INITCAP(m.fname || ' ' || m.lname) AS manager_name, " +
            "      UPPER(TRIM(unnest( " +
            "         CASE " +
            "            WHEN mrs.schedule IS NULL OR array_length(mrs.schedule, 1) IS NULL " +
            "               THEN ARRAY['unscheduled']::varchar[] " +
            "            ELSE mrs.schedule " +
            "         END " +
            "      ))) AS shift_slot " +
            "   FROM Managers m " +
            "   JOIN Manages_reg_staff mrs ON m.mid = mrs.mid " +
            "   JOIN Regular_Staff rs ON mrs.jib = rs.jib " +
            "), " +
            "ShiftCoverage AS ( " +
            "   SELECT " +
            "      sa.shift_slot, " +
            "      SPLIT_PART(sa.shift_slot, ' ', 1) AS day_abbrev, " +
            "      NULLIF(SPLIT_PART(sa.shift_slot, ' ', 2), '') AS time_window, " +
            "      CASE SPLIT_PART(sa.shift_slot, ' ', 1) " +
            "         WHEN 'MON' THEN 1 " +
            "         WHEN 'TUE' THEN 2 " +
            "         WHEN 'WED' THEN 3 " +
            "         WHEN 'THU' THEN 4 " +
            "         WHEN 'FRI' THEN 5 " +
            "         WHEN 'SAT' THEN 6 " +
            "         WHEN 'SUN' THEN 7 " +
            "         ELSE 8 " +
            "      END AS day_order, " +
            "      COUNT(DISTINCT sa.jib) AS assigned_staff, " +
            "      STRING_AGG(DISTINCT sa.job_title, ', ' ORDER BY sa.job_title) AS roles_covered, " +
            "      STRING_AGG(DISTINCT sa.manager_name, ', ' ORDER BY sa.manager_name) AS managers_on_shift " +
            "   FROM ShiftAssignments sa " +
            "   WHERE sa.shift_slot <> '' " +
            "   GROUP BY sa.shift_slot " +
            ") " +
            "SELECT " +
            "   1 AS section_order, " +
            "   rc.staff_count AS sort_primary, " +
            "   rc.job_title AS item_label, " +
            "   '' AS day_abbrev, " +
            "   '' AS time_window, " +
            "   CAST(rc.staff_count AS VARCHAR) AS headcount, " +
            "   CAST(rc.manager_count AS VARCHAR) AS manager_count, " +
            "   CAST(rc.avg_days_per_week AS VARCHAR) AS avg_days, " +
            "   rc.supervising_managers AS detail_col_1, " +
            "   '' AS detail_col_2, " +
            "   CASE " +
            "      WHEN rc.staff_count <= (SELECT AVG(staff_count) FROM RoleCounts) " +
            "         THEN 'UNDERSTAFFED (<= Avg ' || (SELECT ROUND(AVG(staff_count), 1) FROM RoleCounts) || ')' " +
            "      ELSE 'Adequately Staffed' " +
            "   END AS staffing_status " +
            "FROM RoleCounts rc " +
            "UNION ALL " +
            "SELECT " +
            "   2 AS section_order, " +
            "   sc.day_order AS sort_primary, " +
            "   sc.shift_slot AS item_label, " +
            "   sc.day_abbrev, " +
            "   COALESCE(sc.time_window, 'UNSCHEDULED') AS time_window, " +
            "   CAST(sc.assigned_staff AS VARCHAR) AS headcount, " +
            "   '' AS manager_count, " +
            "   '' AS avg_days, " +
            "   sc.roles_covered AS detail_col_1, " +
            "   sc.managers_on_shift AS detail_col_2, " +
            "   CASE " +
            "      WHEN sc.assigned_staff <= (SELECT AVG(assigned_staff) FROM ShiftCoverage) " +
            "         THEN 'UNDERSTAFFED (<= Avg ' || (SELECT ROUND(AVG(assigned_staff), 1) FROM ShiftCoverage) || ')' " +
            "      ELSE 'Normal Coverage' " +
            "   END AS staffing_status " +
            "FROM ShiftCoverage sc " +
            "ORDER BY section_order ASC, sort_primary ASC, item_label ASC;";

         List<String[]> roleRows = new ArrayList<>();
         List<String[]> shiftRows = new ArrayList<>();
         int understaffedRoles = 0;
         int understaffedShifts = 0;

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) {
               int section = rs.getInt("section_order");
               String status = rs.getString("staffing_status");
               if (section == 1) {
                  if (status != null && status.startsWith("UNDERSTAFFED")) understaffedRoles++;
                  roleRows.add(new String[] {
                     rs.getString("item_label"),
                     rs.getString("headcount"),
                     rs.getString("manager_count"),
                     rs.getString("avg_days"),
                     rs.getString("detail_col_1"),
                     status
                  });
               } else {
                  if (status != null && status.startsWith("UNDERSTAFFED")) understaffedShifts++;
                  shiftRows.add(new String[] {
                     rs.getString("day_abbrev"),
                     rs.getString("time_window"),
                     rs.getString("headcount"),
                     rs.getString("detail_col_1"),
                     rs.getString("detail_col_2"),
                     status
                  });
               }
            }
         }

         System.out.println("[1] STADIUM OPERATIONS HEADCOUNT BY JOB TITLE (JOINED VIA MANAGES_REG_STAFF)");
         printFormattedAsciiTable(
            new String[] {"Job Title", "Staff", "Managers", "Avg Days/Wk", "Supervising Manager(s)", "Staffing Status"},
            roleRows
         );
         System.out.println("Summary: " + roleRows.size() + " job categories | " + understaffedRoles + " understaffed role(s)\n");

         System.out.println("[2] WEEKLY SHIFT COVERAGE & UNDERSTAFFED SHIFTS (CHRONOLOGICAL: MON -> SUN)");
         if (shiftRows.isEmpty()) {
            System.out.println("(No shift records found)");
         } else {
            String currentDay = "";
            int totalShifts = shiftRows.size();
            final int shiftChunkSize = 10;
            boolean isPaginated = totalShifts > shiftChunkSize;
            int valueWidth = Math.max(30, MAX_TERMINAL_WIDTH - 28);

            for (int start = 0; start < totalShifts; start += shiftChunkSize) {
               int end = Math.min(start + shiftChunkSize, totalShifts);
               for (int idx = start; idx < end; idx++) {
                  String[] r = shiftRows.get(idx);
                  // r[0]=day_abbrev, r[1]=time_window, r[2]=headcount, r[3]=roles, r[4]=managers, r[5]=status
                  String day = r[0];
                  if (!day.equals(currentDay)) {
                     currentDay = day;
                     System.out.println("\n================================================================================");
                     System.out.println(" >> " + expandDayName(day));
                     System.out.println("================================================================================");
                  }
                  int shiftNum = idx + 1;
                  System.out.println("--------------------------------------------------------------------------------");
                  System.out.println(" SHIFT #" + shiftNum + (isPaginated ? " of " + totalShifts : "") + "  |  " + r[1] + "  |  " + r[5]);
                  System.out.println("--------------------------------------------------------------------------------");
                  System.out.printf("  %-22s : %s%n", "Time Window", r[1]);
                  System.out.printf("  %-22s : %s%n", "Assigned Staff", r[2]);
                  System.out.printf("  %-22s : %s%n", "Shift Status", r[5]);

                  List<String> wrappedRoles = wrapText(r[3], valueWidth);
                  System.out.printf("  %-22s : %s%n", "Job Roles Covered", wrappedRoles.get(0));
                  for (int w = 1; w < wrappedRoles.size(); w++) {
                     System.out.printf("  %-22s   %s%n", "", wrappedRoles.get(w));
                  }

                  List<String> wrappedMgrs = wrapText(r[4], valueWidth);
                  System.out.printf("  %-22s : %s%n", "Supervising Manager(s)", wrappedMgrs.get(0));
                  for (int w = 1; w < wrappedMgrs.size(); w++) {
                     System.out.printf("  %-22s   %s%n", "", wrappedMgrs.get(w));
                  }
                  System.out.println();
               }

               if (end < totalShifts) {
                  int nextEnd = Math.min(end + shiftChunkSize, totalShifts);
                  System.out.println("--- Showing Shifts " + (start + 1) + " to " + end + " of " + totalShifts + " ---");
                  boolean shouldContinue = false;
                  while (true) {
                     System.out.print("Enter 1 to continue (Shifts " + (end + 1) + " to " + nextEnd + "), or 0 to stop: ");
                     try {
                        String line = in.readLine();
                        if (line == null) {
                           shouldContinue = false;
                           break;
                        }
                        int nav = Integer.parseInt(line.trim());
                        if (nav == 1) {
                           System.out.println();
                           shouldContinue = true;
                           break;
                        } else if (nav == 0) {
                           System.out.println("(Stopped displaying remaining shifts)");
                           shouldContinue = false;
                           break;
                        } else {
                           System.out.println("Invalid input! Please enter 1 to continue or 0 to stop.");
                        }
                     } catch (Exception e) {
                        System.out.println("Invalid input! Please enter 1 to continue or 0 to stop.");
                     }
                  }
                  if (!shouldContinue) {
                     break;
                  }
               }
            }
         }
         System.out.println("Summary: " + shiftRows.size() + " distinct shifts | " + understaffedShifts + " understaffed shift(s)");
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }


   // =========================================================================
   // QUERY 7: PLAYERS WHO GENERATE MORE YARDS THAN AVERAGE FOR THEIR POSITION
   // =========================================================================

   public static void Query7(EmbeddedSQL esql){
      try{
         System.out.println("\n========================================================================================");
         System.out.println("            PLAYERS WHO GENERATE MORE YARDS THAN AVERAGE FOR THEIR POSITION");
         System.out.println("========================================================================================\n");

         String query =
            "WITH All_Offensive_Players AS ( " +
            "    SELECT " +
            "        tp.pid AS player_id, " +
            "        tp.fname, " +
            "        tp.lname, " +
            "        tp.positions, " +
            "        'team player' AS player_type, " +
            "        (osh.passing_yards + " +
            "         osh.rushing_yards + " +
            "         osh.receiving_yards) AS total_yards " +
            "    FROM Team_Players tp " +
            "    JOIN Offensive_Stats_Home osh " +
            "        ON tp.pid = osh.pid " +
            "    UNION ALL " +
            "    SELECT " +
            "        op.opid AS player_id, " +
            "        op.fname, " +
            "        op.lname, " +
            "        op.positions, " +
            "        op.team AS player_type, " +
            "        (osa.passing_yards + " +
            "         osa.rushing_yards + " +
            "         osa.receiving_yards) AS total_yards " +
            "    FROM Opposing_Players op " +
            "    JOIN Offensive_Stats_Away osa " +
            "        ON op.opid = osa.opid " +
            ") " +
            "SELECT " +
            "    a1.player_id, " +
            "    INITCAP(a1.fname || ' ' || a1.lname) AS player_name, " +
            "    INITCAP(a1.positions) AS position, " +
            "    INITCAP(a1.player_type) AS player_type, " +
            "    a1.total_yards " +
            "FROM All_Offensive_Players a1 " +
            "WHERE a1.total_yards > " +
            "( " +
            "    SELECT AVG(a2.total_yards) " +
            "    FROM All_Offensive_Players a2 " +
            "    WHERE a2.positions = a1.positions " +
            ") " +
            "ORDER BY a1.positions, a1.total_yards DESC;";

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            int rowCount = printResultSet(rs);
            System.out.println("\ntotal player(s): " + rowCount);
         }
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }


   // =========================================================================
   // QUERY 8: NFL COMPLIANCE AUDIT
   // =========================================================================

   private static void printWrappedComplianceDetails(String label, String pipeDelimitedItems) {
      if (pipeDelimitedItems == null || pipeDelimitedItems.trim().isEmpty()) {
         return;
      }
      String[] items = pipeDelimitedItems.split("\\s*\\|\\s*");
      System.out.println("  * " + label + " (" + items.length + "):");
      for (int i = 0; i < items.length; i++) {
         System.out.println("      " + (i + 1) + ". " + items[i].trim());
      }
   }

   public static void Query8(EmbeddedSQL esql){
      try{
         System.out.println("\n==========================================================================================================");
         System.out.println("                                       NFL COMPLIANCE AUDIT REPORT");
         System.out.println("==========================================================================================================\n");

         // Unified SQL audit query covering:
         //   1) Active vs. Practice Squad Limit Audit (53-man active limit, 16/17-man practice squad limit,
         //      excluding Injured Reserve 'ir' players per fn_enforce_roster_caps)
         //   2) Duplicate Active Jersey Number Check (no two active/regular players share a jersey_number)
         //   3) Head Coach Cardinality Check (at most 1 Head Coach in Coaches)
         //   4) Mentorship Experience Rule Check (mentor.experience > mentee.experience per fn_validate_mentorship)
         //   5) Regular Staff Manager Assignment Check (Manages_reg_staff coverage)
         //   6) Total Franchise Payroll by Department (UNION ALL across all 7 employee tables)
         String query =
            "WITH RosterCounts AS ( " +
            "   SELECT " +
            "      COUNT(*) FILTER (WHERE LOWER(regular_practice_squad) = 'regular' AND LOWER(health_status) <> 'ir') AS active_count, " +
            "      COUNT(*) FILTER (WHERE LOWER(regular_practice_squad) = 'regular' AND LOWER(health_status) = 'ir') AS active_ir_count, " +
            "      COUNT(*) FILTER (WHERE LOWER(regular_practice_squad) = 'practice squad' AND LOWER(health_status) <> 'ir') AS ps_count, " +
            "      COUNT(*) FILTER (WHERE LOWER(regular_practice_squad) = 'practice squad' AND LOWER(health_status) = 'ir') AS ps_ir_count " +
            "   FROM Team_Players " +
            "), " +
            "DuplicateJerseys AS ( " +
            "   SELECT " +
            "      jersey_number, " +
            "      COUNT(*) AS player_count, " +
            "      STRING_AGG('#' || jersey_number || ' ' || INITCAP(fname || ' ' || lname) || ' (pid=' || pid || ')', ', ' ORDER BY pid) AS players " +
            "   FROM Team_Players " +
            "   WHERE LOWER(regular_practice_squad) = 'regular' " +
            "     AND jersey_number IS NOT NULL " +
            "   GROUP BY jersey_number " +
            "   HAVING COUNT(*) > 1 " +
            "), " +
            "HeadCoachCount AS ( " +
            "   SELECT " +
            "      COUNT(*) AS hc_count, " +
            "      COALESCE(STRING_AGG(INITCAP(fname || ' ' || lname) || ' (cid=' || cid || ')', ', ' ORDER BY cid), 'None') AS head_coaches " +
            "   FROM Coaches " +
            "   WHERE LOWER(position) = 'head coach' " +
            "), " +
            "MentorshipViolations AS ( " +
            "   SELECT " +
            "      mentee.pid AS mentee_pid, " +
            "      INITCAP(mentee.fname || ' ' || mentee.lname) || ' (pid=' || mentee.pid || ', ' || UPPER(mentee.positions) || ', exp=' || COALESCE(CAST(mentee.experience AS VARCHAR), 'NULL') || ')' || " +
            "      ' -> Mentor: ' || INITCAP(mentor.fname || ' ' || mentor.lname) || ' (pid=' || mentor.pid || ', ' || UPPER(mentor.positions) || ', exp=' || COALESCE(CAST(mentor.experience AS VARCHAR), 'NULL') || ')' AS detail " +
            "   FROM Team_Players mentee " +
            "   JOIN Team_Players mentor ON mentee.mentor_pid = mentor.pid " +
            "   WHERE mentor.experience IS NOT NULL " +
            "     AND mentee.experience IS NOT NULL " +
            "     AND mentor.experience <= mentee.experience " +
            "), " +
            "UnassignedStaff AS ( " +
            "   SELECT " +
            "      rs.jib, " +
            "      INITCAP(rs.fname || ' ' || rs.lname) || ' (jib=' || rs.jib || ')' AS detail " +
            "   FROM Regular_Staff rs " +
            "   WHERE NOT EXISTS (SELECT 1 FROM Manages_reg_staff mrs WHERE mrs.jib = rs.jib) " +
            "), " +
            "PayrollByDept AS ( " +
            "   SELECT 1 AS dept_order, 'Team Players' AS department, COUNT(*) AS headcount, COALESCE(SUM(salary), 0)::numeric(14,2) AS total_salary, COALESCE(ROUND(AVG(salary)::numeric, 2), 0.00) AS avg_salary FROM Team_Players " +
            "   UNION ALL " +
            "   SELECT 2 AS dept_order, 'Coaches' AS department, COUNT(*) AS headcount, COALESCE(SUM(salary), 0)::numeric(14,2) AS total_salary, COALESCE(ROUND(AVG(salary)::numeric, 2), 0.00) AS avg_salary FROM Coaches " +
            "   UNION ALL " +
            "   SELECT 3 AS dept_order, 'Managers' AS department, COUNT(*) AS headcount, COALESCE(SUM(salary), 0)::numeric(14,2) AS total_salary, COALESCE(ROUND(AVG(salary)::numeric, 2), 0.00) AS avg_salary FROM Managers " +
            "   UNION ALL " +
            "   SELECT 4 AS dept_order, 'Team Doctors' AS department, COUNT(*) AS headcount, COALESCE(SUM(salary), 0)::numeric(14,2) AS total_salary, COALESCE(ROUND(AVG(salary)::numeric, 2), 0.00) AS avg_salary FROM Team_Doctors " +
            "   UNION ALL " +
            "   SELECT 5 AS dept_order, 'Trainers' AS department, COUNT(*) AS headcount, COALESCE(SUM(salary), 0)::numeric(14,2) AS total_salary, COALESCE(ROUND(AVG(salary)::numeric, 2), 0.00) AS avg_salary FROM Trainers " +
            "   UNION ALL " +
            "   SELECT 6 AS dept_order, 'Statistical Team' AS department, COUNT(*) AS headcount, COALESCE(SUM(salary), 0)::numeric(14,2) AS total_salary, COALESCE(ROUND(AVG(salary)::numeric, 2), 0.00) AS avg_salary FROM Statistical_Team " +
            "   UNION ALL " +
            "   SELECT 7 AS dept_order, 'Regular Staff' AS department, COUNT(*) AS headcount, COALESCE(SUM(salary), 0)::numeric(14,2) AS total_salary, COALESCE(ROUND(AVG(salary)::numeric, 2), 0.00) AS avg_salary FROM Regular_Staff " +
            ") " +
            "SELECT " +
            "   1 AS section_order, " +
            "   1 AS row_order, " +
            "   'Active Roster Limit (53-Man Max)' AS col1, " +
            "   CAST(active_count AS VARCHAR) || ' / 53 (IR: ' || active_ir_count || ')' AS col2, " +
            "   'Excludes ' || active_ir_count || ' IR player(s) (' || (active_count + active_ir_count) || ' total Regular)' AS col3, " +
            "   CASE WHEN active_count <= 53 THEN 'PASS' ELSE 'FAIL (+' || (active_count - 53) || ' over)' END AS col4, " +
            "   '' AS col5 " +
            "FROM RosterCounts " +
            "UNION ALL " +
            "SELECT " +
            "   1 AS section_order, " +
            "   2 AS row_order, " +
            "   'Practice Squad Limit (17-Man Max)' AS col1, " +
            "   CAST(ps_count AS VARCHAR) || ' / 17 (IR: ' || ps_ir_count || ')' AS col2, " +
            "   'Excludes ' || ps_ir_count || ' IR player(s) (' || (ps_count + ps_ir_count) || ' total PS)' AS col3, " +
            "   CASE " +
            "      WHEN ps_count <= 16 THEN 'PASS (Std 16-Man)' " +
            "      WHEN ps_count = 17 THEN 'PASS (Intl 17-Man)' " +
            "      ELSE 'FAIL (+' || (ps_count - 17) || ' over)' " +
            "   END AS col4, " +
            "   '' AS col5 " +
            "FROM RosterCounts " +
            "UNION ALL " +
            "SELECT " +
            "   1 AS section_order, " +
            "   3 AS row_order, " +
            "   'Active Jersey Uniqueness' AS col1, " +
            "   CAST((SELECT COUNT(*) FROM DuplicateJerseys) AS VARCHAR) || ' duplicate(s)' AS col2, " +
            "   CASE WHEN (SELECT COUNT(*) FROM DuplicateJerseys) = 0 THEN 'All active jerseys unique' ELSE 'See violation breakdown below' END AS col3, " +
            "   CASE WHEN (SELECT COUNT(*) FROM DuplicateJerseys) = 0 THEN 'PASS' ELSE 'FAIL' END AS col4, " +
            "   COALESCE((SELECT STRING_AGG(players, ' | ' ORDER BY jersey_number) FROM DuplicateJerseys), '') AS col5 " +
            "UNION ALL " +
            "SELECT " +
            "   1 AS section_order, " +
            "   4 AS row_order, " +
            "   'Head Coach Cardinality (Max 1)' AS col1, " +
            "   CAST(hc_count AS VARCHAR) || ' Head Coach' AS col2, " +
            "   head_coaches AS col3, " +
            "   CASE WHEN hc_count <= 1 THEN 'PASS' ELSE 'FAIL' END AS col4, " +
            "   CASE WHEN hc_count > 1 THEN head_coaches ELSE '' END AS col5 " +
            "FROM HeadCoachCount " +
            "UNION ALL " +
            "SELECT " +
            "   1 AS section_order, " +
            "   5 AS row_order, " +
            "   'Mentorship Rule (Mentor > Mentee)' AS col1, " +
            "   CAST((SELECT COUNT(*) FROM MentorshipViolations) AS VARCHAR) || ' violation(s)' AS col2, " +
            "   CASE WHEN (SELECT COUNT(*) FROM MentorshipViolations) = 0 THEN 'All mentors exceed mentee exp' ELSE 'See violation breakdown below' END AS col3, " +
            "   CASE WHEN (SELECT COUNT(*) FROM MentorshipViolations) = 0 THEN 'PASS' ELSE 'FAIL' END AS col4, " +
            "   COALESCE((SELECT STRING_AGG(detail, ' | ' ORDER BY mentee_pid) FROM MentorshipViolations), '') AS col5 " +
            "UNION ALL " +
            "SELECT " +
            "   1 AS section_order, " +
            "   6 AS row_order, " +
            "   'Regular Staff Supervision' AS col1, " +
            "   CAST((SELECT COUNT(*) FROM UnassignedStaff) AS VARCHAR) || ' unassigned' AS col2, " +
            "   CASE WHEN (SELECT COUNT(*) FROM UnassignedStaff) = 0 THEN 'All staff assigned to >= 1 mgr' ELSE 'See violation breakdown below' END AS col3, " +
            "   CASE WHEN (SELECT COUNT(*) FROM UnassignedStaff) = 0 THEN 'PASS' ELSE 'FAIL' END AS col4, " +
            "   COALESCE((SELECT STRING_AGG(detail, ' | ' ORDER BY jib) FROM UnassignedStaff), '') AS col5 " +
            "UNION ALL " +
            "SELECT " +
            "   2 AS section_order, " +
            "   dept_order AS row_order, " +
            "   department AS col1, " +
            "   CAST(headcount AS VARCHAR) AS col2, " +
            "   '$' || TO_CHAR(total_salary, 'FM999,999,990.00') AS col3, " +
            "   '$' || TO_CHAR(avg_salary, 'FM999,999,990.00') AS col4, " +
            "   '' AS col5 " +
            "FROM PayrollByDept " +
            "UNION ALL " +
            "SELECT " +
            "   2 AS section_order, " +
            "   99 AS row_order, " +
            "   'TOTAL FRANCHISE PAYROLL' AS col1, " +
            "   CAST(SUM(headcount) AS VARCHAR) AS col2, " +
            "   '$' || TO_CHAR(SUM(total_salary), 'FM999,999,990.00') AS col3, " +
            "   '$' || TO_CHAR(COALESCE(ROUND(SUM(total_salary) / NULLIF(SUM(headcount), 0), 2), 0.00), 'FM999,999,990.00') AS col4, " +
            "   '' AS col5 " +
            "FROM PayrollByDept " +
            "ORDER BY section_order ASC, row_order ASC;";

         List<String[]> complianceRows = new ArrayList<>();
         List<String[]> violationDetails = new ArrayList<>();
         List<String[]> payrollRows = new ArrayList<>();
         int failedChecks = 0;

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) {
               int section = rs.getInt("section_order");
               if (section == 1) {
                  String rule = rs.getString("col1");
                  String status = rs.getString("col4");
                  String extraDetail = rs.getString("col5");
                  if (status != null && status.startsWith("FAIL")) {
                     failedChecks++;
                     if (extraDetail != null && !extraDetail.trim().isEmpty()) {
                        violationDetails.add(new String[] { rule, extraDetail });
                     }
                  }
                  complianceRows.add(new String[] {
                     rule,
                     rs.getString("col2"),
                     rs.getString("col3"),
                     status
                  });
               } else {
                  payrollRows.add(new String[] {
                     rs.getString("col1"),
                     rs.getString("col2"),
                     rs.getString("col3"),
                     rs.getString("col4")
                  });
               }
            }
         }

         System.out.println("[1] ROSTER, JERSEY, HIERARCHY & STAFFING COMPLIANCE CHECKS");
         printFormattedAsciiTable(
            new String[] {"Compliance Rule", "Observed", "Rule Summary", "Status"},
            complianceRows
         );
         System.out.println("Compliance Summary: " + (complianceRows.size() - failedChecks) + " / " + complianceRows.size() + " checks passed | " + failedChecks + " check(s) failed");

         if (!violationDetails.isEmpty()) {
            System.out.println("\n[1B] COMPLIANCE VIOLATION BREAKDOWN");
            System.out.println("----------------------------------------------------------------------------------------------------------");
            for (String[] vd : violationDetails) {
               printWrappedComplianceDetails(vd[0], vd[1]);
            }
            System.out.println("----------------------------------------------------------------------------------------------------------");
         }
         System.out.println();

         System.out.println("[2] TOTAL FRANCHISE PAYROLL BY DEPARTMENT (ALL 7 EMPLOYEE ENTITIES)");
         printFormattedAsciiTable(
            new String[] {"Department", "Headcount", "Total Salary", "Avg Salary"},
            payrollRows
         );
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }


   // =========================================================================
   // QUERY 9: FRANCHISE HIERARCHY REPORT (PLAYER MENTORSHIP & COACHING CHAIN)
   // =========================================================================

   public static void Query9(EmbeddedSQL esql){
      try{
         System.out.println("\n==========================================================================================================");
         System.out.println("             FRANCHISE HIERARCHY REPORT: PLAYER MENTORSHIP & COACHING CHAIN OF COMMAND");
         System.out.println("==========================================================================================================\n");

         // Unified SQL report combining two self-join hierarchy queries:
         //   1) Veteran-Rookie Mentorship Pairs: Self-joins Team_Players (mentee -> mentor_pid)
         //      to display mentees, their assigned mentor, and the experience gap between them.
         //   2) Coaching Chain of Command & Hiring Manager: Self-joins Coaches (assistant -> reports_to_cid)
         //      to map coaches to their supervising coordinator/coach, and joins Managers (mid) to show who hired them.
         String query =
            "WITH MentorshipPairs AS ( " +
            "   SELECT " +
            "      mentee.pid AS mentee_pid, " +
            "      INITCAP(mentee.fname || ' ' || mentee.lname) || ' (#' || COALESCE(CAST(mentee.jersey_number AS VARCHAR), 'N/A') || ', ' || UPPER(mentee.positions) || ')' AS mentee_info, " +
            "      COALESCE(CAST(mentee.experience AS VARCHAR) || ' yrs', 'N/A') AS mentee_exp, " +
            "      INITCAP(mentor.fname || ' ' || mentor.lname) || ' (#' || COALESCE(CAST(mentor.jersey_number AS VARCHAR), 'N/A') || ', ' || UPPER(mentor.positions) || ')' AS mentor_info, " +
            "      COALESCE(CAST(mentor.experience AS VARCHAR) || ' yrs', 'N/A') AS mentor_exp, " +
            "      CASE " +
            "         WHEN mentor.experience IS NOT NULL AND mentee.experience IS NOT NULL " +
            "            THEN CAST((mentor.experience - mentee.experience) AS VARCHAR) || ' yrs' " +
            "         ELSE 'N/A' " +
            "      END AS exp_gap, " +
            "      COALESCE(mentor.experience - mentee.experience, -999) AS sort_gap " +
            "   FROM Team_Players mentee " +
            "   JOIN Team_Players mentor ON mentee.mentor_pid = mentor.pid " +
            "), " +
            "CoachingTree AS ( " +
            "   WITH RECURSIVE Hierarchy AS ( " +
            "      SELECT " +
            "         c.cid, " +
            "         c.fname, " +
            "         c.lname, " +
            "         c.position, " +
            "         c.defensive_offensive, " +
            "         c.mid, " +
            "         c.reports_to_cid, " +
            "         0 AS depth, " +
            "         CASE " +
            "            WHEN LOWER(c.position) = 'head coach' THEN 1 " +
            "            WHEN LOWER(c.defensive_offensive) = 'offensive' THEN 2 " +
            "            WHEN LOWER(c.defensive_offensive) = 'defensive' THEN 3 " +
            "            WHEN LOWER(c.defensive_offensive) = 'special teams' THEN 4 " +
            "            ELSE 5 " +
            "         END AS unit_order, " +
            "         ARRAY[0, c.cid] AS sort_path " +
            "      FROM Coaches c " +
            "      WHERE c.reports_to_cid IS NULL " +
            "      UNION ALL " +
            "      SELECT " +
            "         sub.cid, " +
            "         sub.fname, " +
            "         sub.lname, " +
            "         sub.position, " +
            "         sub.defensive_offensive, " +
            "         sub.mid, " +
            "         sub.reports_to_cid, " +
            "         h.depth + 1 AS depth, " +
            "         CASE " +
            "            WHEN h.depth = 0 THEN " +
            "               CASE " +
            "                  WHEN LOWER(sub.defensive_offensive) = 'offensive' THEN 2 " +
            "                  WHEN LOWER(sub.defensive_offensive) = 'defensive' THEN 3 " +
            "                  WHEN LOWER(sub.defensive_offensive) = 'special teams' THEN 4 " +
            "                  ELSE 5 " +
            "               END " +
            "            ELSE h.unit_order " +
            "         END AS unit_order, " +
            "         h.sort_path || ARRAY[ " +
            "            CASE " +
            "               WHEN LOWER(sub.position) LIKE '%coordinator%' AND LOWER(sub.position) NOT LIKE '%pass game%' AND LOWER(sub.position) NOT LIKE '%run game%' THEN 1 " +
            "               WHEN LOWER(sub.position) LIKE '%coordinator%' THEN 2 " +
            "               WHEN LOWER(sub.position) NOT LIKE 'assistant%' AND LOWER(sub.position) NOT LIKE '%quality control%' THEN 3 " +
            "               ELSE 4 " +
            "            END, " +
            "            sub.cid " +
            "         ] AS sort_path " +
            "      FROM Coaches sub " +
            "      JOIN Hierarchy h ON sub.reports_to_cid = h.cid " +
            "   ) " +
            "   SELECT " +
            "      h.cid AS coach_cid, " +
            "      h.unit_order, " +
            "      h.sort_path, " +
            "      CASE h.unit_order " +
            "         WHEN 1 THEN 'HEAD COACH' " +
            "         WHEN 2 THEN 'OFFENSIVE STAFF' " +
            "         WHEN 3 THEN 'DEFENSIVE STAFF' " +
            "         WHEN 4 THEN 'SPECIAL TEAMS STAFF' " +
            "         ELSE 'GENERAL STAFF' " +
            "      END AS unit_banner, " +
            "      CASE " +
            "         WHEN h.depth = 0 THEN '' " +
            "         ELSE REPEAT('    ', h.depth - 1) || '|-- ' " +
            "      END || INITCAP(h.fname || ' ' || h.lname) || ' (#' || h.cid || ')' AS tree_coach, " +
            "      REPLACE(REPLACE(REPLACE(INITCAP(h.position), ' Iii', ' III'), ' Ii', ' II'), ' Iv', ' IV') AS role_title, " +
            "      COALESCE( " +
            "         INITCAP(sup.fname || ' ' || sup.lname) || ' (' || " +
            "         REPLACE(REPLACE(REPLACE(INITCAP(sup.position), ' Iii', ' III'), ' Ii', ' II'), ' Iv', ' IV') || ')', " +
            "         '— (Top of Hierarchy)' " +
            "      ) AS supervisor_info, " +
            "      INITCAP(m.fname || ' ' || m.lname) || ' (' || " +
            "         CASE " +
            "            WHEN LOWER(m.rank) LIKE '%general manager%' THEN 'GM' " +
            "            WHEN LOWER(m.rank) LIKE '%vp%' THEN 'VP Ops' " +
            "            ELSE COALESCE(INITCAP(m.rank), 'Mgr') " +
            "         END || ', #' || m.mid || ')' AS hiring_manager " +
            "   FROM Hierarchy h " +
            "   LEFT JOIN Coaches sup ON h.reports_to_cid = sup.cid " +
            "   JOIN Managers m ON h.mid = m.mid " +
            ") " +
            "SELECT " +
            "   1 AS section_order, " +
            "   sort_gap AS sort_primary, " +
            "   ARRAY[mentee_pid] AS sort_path, " +
            "   mentee_info AS col1, " +
            "   mentee_exp AS col2, " +
            "   mentor_info AS col3, " +
            "   mentor_exp AS col4, " +
            "   exp_gap AS col5 " +
            "FROM MentorshipPairs " +
            "UNION ALL " +
            "SELECT " +
            "   2 AS section_order, " +
            "   unit_order AS sort_primary, " +
            "   sort_path, " +
            "   unit_banner AS col1, " +
            "   tree_coach AS col2, " +
            "   role_title AS col3, " +
            "   supervisor_info AS col4, " +
            "   hiring_manager AS col5 " +
            "FROM CoachingTree " +
            "ORDER BY section_order ASC, sort_primary ASC, sort_path ASC;";

         List<String[]> mentorshipRows = new ArrayList<>();
         List<String[]> coachingRows = new ArrayList<>();

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) {
               int section = rs.getInt("section_order");
               if (section == 1) {
                  mentorshipRows.add(new String[] {
                     rs.getString("col1"),
                     rs.getString("col2"),
                     rs.getString("col3"),
                     rs.getString("col4"),
                     rs.getString("col5")
                  });
               } else {
                  coachingRows.add(new String[] {
                     rs.getString("col1"), // unit_banner
                     rs.getString("col2"), // tree_coach
                     rs.getString("col3"), // role_title
                     rs.getString("col4"), // supervisor_info
                     rs.getString("col5")  // hiring_manager
                  });
               }
            }
         }

         System.out.println("[1] VETERAN-ROOKIE MENTORSHIP PAIRS (TEAM_PLAYERS SELF-JOIN)");
         printFormattedAsciiTable(
            new String[] {"Mentee (Player)", "Mentee Exp", "Assigned Mentor", "Mentor Exp", "Experience Gap"},
            mentorshipRows
         );
         System.out.println("Total mentorship pair(s): " + mentorshipRows.size() + "\n");

         System.out.println("[2] COACHING CHAIN OF COMMAND & HIRING MANAGER (COACHES SELF-JOIN + MANAGERS)");
         if (coachingRows.isEmpty()) {
            System.out.println("(No coaching records found)");
         } else {
            String[] coachHeaders = new String[] {"Coach (Hierarchy)", "Role / Title", "Reports To", "Hired By"};
            int numCol = coachHeaders.length;
            int[] colWidths = new int[numCol];
            for (int i = 0; i < numCol; i++) {
               colWidths[i] = coachHeaders[i].length();
            }
            for (String[] r : coachingRows) {
               for (int i = 0; i < numCol; i++) {
                  String val = (r[i + 1] == null) ? "NULL" : r[i + 1];
                  if (val.length() > colWidths[i]) {
                     colWidths[i] = val.length();
                  }
               }
            }

            int totalWidth = 1;
            for (int w : colWidths) totalWidth += w + 3;

            if (totalWidth > MAX_TERMINAL_WIDTH) {
               String currentUnit = "";
               for (String[] r : coachingRows) {
                  String unit = r[0];
                  if (!unit.equals(currentUnit)) {
                     currentUnit = unit;
                     System.out.println("\n================================================================================");
                     System.out.println(" >> " + unit);
                     System.out.println("================================================================================");
                  }
                  String coachDisplay = (r[1] == null) ? "NULL" : r[1].trim();
                  System.out.println("  * " + coachDisplay);
                  System.out.printf("      %-13s : %s%n", "Role / Title", r[2]);
                  System.out.printf("      %-13s : %s%n", "Reports To", r[3]);
                  System.out.printf("      %-13s : %s%n", "Hired By", r[4]);
               }
            } else {
               StringBuilder border = new StringBuilder("+");
               for (int w : colWidths) {
                  for (int j = 0; j < w + 2; j++) border.append("-");
                  border.append("+");
               }
               String borderLine = border.toString();

               System.out.println(borderLine);
               System.out.print("|");
               for (int i = 0; i < numCol; i++) {
                  System.out.printf(" %-" + colWidths[i] + "s |", coachHeaders[i]);
               }
               System.out.println();
               System.out.println(borderLine);

               String currentUnit = "";
               for (String[] r : coachingRows) {
                  String unit = r[0];
                  if (!unit.equals(currentUnit)) {
                     if (!currentUnit.isEmpty()) {
                        System.out.println(borderLine);
                     }
                     currentUnit = unit;
                     String bannerText = ">> " + unit;
                     int innerWidth = borderLine.length() - 4;
                     System.out.printf("| %-" + innerWidth + "s |%n", bannerText);
                     System.out.println(borderLine);
                  }
                  System.out.print("|");
                  for (int i = 0; i < numCol; i++) {
                     String val = (r[i + 1] == null) ? "NULL" : r[i + 1];
                     System.out.printf(" %-" + colWidths[i] + "s |", val);
                  }
                  System.out.println();
               }
               System.out.println(borderLine);
            }
         }
         System.out.println("Total coach(es) evaluated: " + coachingRows.size());
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }


   // =========================================================================
   // QUERY 10: SPECIAL TEAMS KICKING & RETURN SUMMARY (HOME PLAYERS)
   // =========================================================================

   public static void Query10(EmbeddedSQL esql){
      try{
         System.out.println("\n==========================================================================================================");
         System.out.println("                      SPECIAL TEAMS KICKING & RETURN SUMMARY (HOME PLAYERS)");
         System.out.println("==========================================================================================================\n");

         // Aggregates field goal accuracy and return yardage from Special_Teams_Stats_Home
         // joined with Team_Players for all home special teams contributors, showing both
         // team-wide aggregate totals/rates and per-player kicking, punting, and return breakdowns.
         String query =
            "WITH HomeST AS ( " +
            "   SELECT " +
            "      tp.pid, " +
            "      INITCAP(tp.fname || ' ' || tp.lname) AS player_name, " +
            "      COALESCE('#' || CAST(tp.jersey_number AS VARCHAR), 'N/A') AS jersey, " +
            "      UPPER(tp.positions) AS positions, " +
            "      st.snaps_played, " +
            "      st.field_goals_made, " +
            "      st.field_goal_attempts, " +
            "      CASE " +
            "         WHEN st.field_goal_attempts > 0 " +
            "            THEN ROUND((st.field_goals_made::numeric / st.field_goal_attempts::numeric) * 100, 1) " +
            "         ELSE NULL " +
            "      END AS fg_pct, " +
            "      COALESCE((SELECT MAX(len) FROM unnest(st.field_goal_kick_lengths) AS len), 0) AS longest_fg, " +
            "      st.extra_points_made, " +
            "      st.extra_point_attempts, " +
            "      st.punt_attempts, " +
            "      st.punt_yards, " +
            "      st.punts_blocked, " +
            "      st.kick_return_yards, " +
            "      st.punt_return_yards, " +
            "      (st.kick_return_yards + st.punt_return_yards) AS total_return_yards, " +
            "      st.penalties " +
            "   FROM Team_Players tp " +
            "   JOIN Special_Teams_Stats_Home st ON tp.pid = st.pid " +
            "), " +
            "TeamTotals AS ( " +
            "   SELECT " +
            "      COUNT(*) AS total_players, " +
            "      COALESCE(SUM(snaps_played), 0) AS total_snaps, " +
            "      COALESCE(SUM(field_goals_made), 0) AS total_fg_made, " +
            "      COALESCE(SUM(field_goal_attempts), 0) AS total_fg_att, " +
            "      CASE " +
            "         WHEN COALESCE(SUM(field_goal_attempts), 0) > 0 " +
            "            THEN CAST(ROUND((SUM(field_goals_made)::numeric / SUM(field_goal_attempts)::numeric) * 100, 1) AS VARCHAR) || '%' " +
            "         ELSE 'N/A' " +
            "      END AS team_fg_pct, " +
            "      COALESCE(MAX(longest_fg), 0) AS team_long_fg, " +
            "      COALESCE(SUM(extra_points_made), 0) AS total_xp_made, " +
            "      COALESCE(SUM(extra_point_attempts), 0) AS total_xp_att, " +
            "      CASE " +
            "         WHEN COALESCE(SUM(extra_point_attempts), 0) > 0 " +
            "            THEN CAST(ROUND((SUM(extra_points_made)::numeric / SUM(extra_point_attempts)::numeric) * 100, 1) AS VARCHAR) || '%' " +
            "         ELSE 'N/A' " +
            "      END AS team_xp_pct, " +
            "      COALESCE(SUM(punt_attempts), 0) AS total_punts, " +
            "      COALESCE(SUM(punt_yards), 0) AS total_punt_yds, " +
            "      CASE " +
            "         WHEN COALESCE(SUM(punt_attempts), 0) > 0 " +
            "            THEN CAST(ROUND(SUM(punt_yards)::numeric / SUM(punt_attempts)::numeric, 1) AS VARCHAR) || ' yds' " +
            "         ELSE 'N/A' " +
            "      END AS avg_punt_yds, " +
            "      COALESCE(SUM(punts_blocked), 0) AS total_punts_blocked, " +
            "      COALESCE(SUM(kick_return_yards), 0) AS total_kr_yds, " +
            "      COALESCE(SUM(punt_return_yards), 0) AS total_pr_yds, " +
            "      COALESCE(SUM(total_return_yards), 0) AS combined_ret_yds, " +
            "      COALESCE(ROUND(AVG(total_return_yards), 1), 0.0) AS avg_ret_yds_per_player " +
            "   FROM HomeST " +
            ") " +
            "SELECT " +
            "   1 AS sec, " +
            "   1 AS ord, " +
            "   'Field Goal Accuracy (Team Total)' AS col1, " +
            "   total_fg_made || ' / ' || total_fg_att || ' (' || team_fg_pct || ')' AS col2, " +
            "   'Longest Made FG: ' || CASE WHEN team_long_fg > 0 THEN team_long_fg || ' yds' ELSE 'N/A' END AS col3, " +
            "   '' AS col4, '' AS col5, '' AS col6, '' AS col7, '' AS col8 " +
            "FROM TeamTotals " +
            "UNION ALL " +
            "SELECT " +
            "   1, 2, " +
            "   'Extra Point Accuracy (Team Total)', " +
            "   total_xp_made || ' / ' || total_xp_att || ' (' || team_xp_pct || ')', " +
            "   'Special Teams Contributors: ' || total_players || ' player(s) (' || total_snaps || ' snaps)', " +
            "   '', '', '', '', '' " +
            "FROM TeamTotals " +
            "UNION ALL " +
            "SELECT " +
            "   1, 3, " +
            "   'Combined Return Yardage (KR + PR)', " +
            "   combined_ret_yds || ' yds total', " +
            "   'Kick Returns: ' || total_kr_yds || ' yds | Punt Returns: ' || total_pr_yds || ' yds (Avg ' || avg_ret_yds_per_player || ' yds/player)', " +
            "   '', '', '', '', '' " +
            "FROM TeamTotals " +
            "UNION ALL " +
            "SELECT " +
            "   1, 4, " +
            "   'Punting & Block Production', " +
            "   total_punts || ' punts / ' || total_punt_yds || ' yds', " +
            "   'Gross Avg: ' || avg_punt_yds || ' | Punts Blocked: ' || total_punts_blocked, " +
            "   '', '', '', '', '' " +
            "FROM TeamTotals " +
            "UNION ALL " +
            "SELECT " +
            "   2 AS sec, " +
            "   -(field_goals_made * 100 + total_return_yards + punt_yards) AS ord, " +
            "   player_name || ' (' || jersey || ')' AS col1, " +
            "   positions AS col2, " +
            "   CAST(snaps_played AS VARCHAR) AS col3, " +
            "   CASE WHEN field_goal_attempts > 0 THEN field_goals_made || '/' || field_goal_attempts || ' (' || fg_pct || '%)' ELSE '0/0 (N/A)' END AS col4, " +
            "   CASE WHEN longest_fg > 0 THEN longest_fg || ' yds' ELSE '-' END AS col5, " +
            "   CASE WHEN extra_point_attempts > 0 THEN extra_points_made || '/' || extra_point_attempts ELSE '0/0' END AS col6, " +
            "   kick_return_yards || ' KR / ' || punt_return_yards || ' PR' AS col7, " +
            "   total_return_yards || ' yds' AS col8 " +
            "FROM HomeST " +
            "ORDER BY sec ASC, ord ASC;";

         List<String[]> summaryRows = new ArrayList<>();
         List<String[]> playerRows = new ArrayList<>();

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) {
               int sec = rs.getInt("sec");
               if (sec == 1) {
                  summaryRows.add(new String[] {
                     rs.getString("col1"),
                     rs.getString("col2"),
                     rs.getString("col3")
                  });
               } else {
                  playerRows.add(new String[] {
                     rs.getString("col1"),
                     rs.getString("col2"),
                     rs.getString("col3"),
                     rs.getString("col4"),
                     rs.getString("col5"),
                     rs.getString("col6"),
                     rs.getString("col7"),
                     rs.getString("col8")
                  });
               }
            }
         }

         System.out.println("[1] TEAM SPECIAL TEAMS AGGREGATE SUMMARY (KICKING ACCURACY & RETURN YARDAGE)");
         printFormattedAsciiTable(
            new String[] {"Special Teams Category", "Aggregate Total / Rate", "Breakdown & Highlights"},
            summaryRows
         );
         System.out.println();

         System.out.println("[2] HOME PLAYER SPECIAL TEAMS BREAKDOWN (SPECIAL_TEAMS_STATS_HOME + TEAM_PLAYERS)");
         printFormattedAsciiTable(
            new String[] {"Home Player", "Pos", "Snaps", "FG Made/Att (%)", "Long FG", "XP Made/Att", "Return Split", "Total Ret Yds"},
            playerRows
         );
         System.out.println("Total home special teams player(s): " + playerRows.size());
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }


   // =========================================================================
   // QUERY 11: OPPONENT & TEAM SCOUTING COVERAGE (STATISTICAL ANALYSTS FOCUS)
   // =========================================================================

   public static void Query11(EmbeddedSQL esql){
      try{
         System.out.println("\n==========================================================================================================");
         System.out.println("             OPPONENT & TEAM SCOUTING COVERAGE (STATISTICAL ANALYSTS FOCUS AUDIT)");
         System.out.println("==========================================================================================================\n");

         // Joins Statistical_Team with Team_Players and Opposing_Players via Analyze_Team and
         // Analyze_Opposing, classifying each player's position unit (Offensive, Defensive, Special Teams)
         // and verifying whether each analyst's scouting assignments align with their focus
         // ('offensive', 'defensive', or 'both'), plus checking coverage of upcoming opponent teams in Games.
         String query =
            "WITH AllAssignments AS ( " +
            "   SELECT " +
            "      st.stid, " +
            "      INITCAP(st.fname || ' ' || st.lname) AS analyst_name, " +
            "      LOWER(st.focus) AS focus_raw, " +
            "      INITCAP(st.focus) AS analyst_focus, " +
            "      'Home' AS player_side, " +
            "      'Home Franchise' AS team_name, " +
            "      tp.pid AS player_id, " +
            "      INITCAP(tp.fname || ' ' || tp.lname) AS player_name, " +
            "      UPPER(tp.positions) AS positions, " +
            "      CASE " +
            "         WHEN UPPER(tp.positions) ~ '(^|[,/ ])(QB|RB|HB|FB|WR|TE|OT|OG|OL|C|LT|RT|LG|RG)($|[,/ ])' " +
            "          AND UPPER(tp.positions) ~ '(^|[,/ ])(DE|DT|NT|DL|LB|ILB|OLB|MLB|EDGE|CB|DB|FS|SS|S)($|[,/ ])' THEN 'Both' " +
            "         WHEN UPPER(tp.positions) ~ '(^|[,/ ])(QB|RB|HB|FB|WR|TE|OT|OG|OL|C|LT|RT|LG|RG)($|[,/ ])' THEN 'Offensive' " +
            "         WHEN UPPER(tp.positions) ~ '(^|[,/ ])(DE|DT|NT|DL|LB|ILB|OLB|MLB|EDGE|CB|DB|FS|SS|S)($|[,/ ])' THEN 'Defensive' " +
            "         WHEN UPPER(tp.positions) ~ '(^|[,/ ])(K|P|LS|KR|PR|ST)($|[,/ ])' THEN 'Special Teams' " +
            "         ELSE 'Other' " +
            "      END AS player_unit, " +
            "      at.date AS report_date, " +
            "      COALESCE(at.analysis, 'No notes') AS analysis_notes " +
            "   FROM Statistical_Team st " +
            "   JOIN Analyze_Team at ON st.stid = at.stid " +
            "   JOIN Team_Players tp ON at.pid = tp.pid " +
            "   UNION ALL " +
            "   SELECT " +
            "      st.stid, " +
            "      INITCAP(st.fname || ' ' || st.lname) AS analyst_name, " +
            "      LOWER(st.focus) AS focus_raw, " +
            "      INITCAP(st.focus) AS analyst_focus, " +
            "      'Away' AS player_side, " +
            "      INITCAP(op.team) AS team_name, " +
            "      op.opid AS player_id, " +
            "      INITCAP(op.fname || ' ' || op.lname) AS player_name, " +
            "      UPPER(op.positions) AS positions, " +
            "      CASE " +
            "         WHEN UPPER(op.positions) ~ '(^|[,/ ])(QB|RB|HB|FB|WR|TE|OT|OG|OL|C|LT|RT|LG|RG)($|[,/ ])' " +
            "          AND UPPER(op.positions) ~ '(^|[,/ ])(DE|DT|NT|DL|LB|ILB|OLB|MLB|EDGE|CB|DB|FS|SS|S)($|[,/ ])' THEN 'Both' " +
            "         WHEN UPPER(op.positions) ~ '(^|[,/ ])(QB|RB|HB|FB|WR|TE|OT|OG|OL|C|LT|RT|LG|RG)($|[,/ ])' THEN 'Offensive' " +
            "         WHEN UPPER(op.positions) ~ '(^|[,/ ])(DE|DT|NT|DL|LB|ILB|OLB|MLB|EDGE|CB|DB|FS|SS|S)($|[,/ ])' THEN 'Defensive' " +
            "         WHEN UPPER(op.positions) ~ '(^|[,/ ])(K|P|LS|KR|PR|ST)($|[,/ ])' THEN 'Special Teams' " +
            "         ELSE 'Other' " +
            "      END AS player_unit, " +
            "      ao.date AS report_date, " +
            "      COALESCE(ao.analysis, 'No notes') AS analysis_notes " +
            "   FROM Statistical_Team st " +
            "   JOIN Analyze_Opposing ao ON st.stid = ao.stid " +
            "   JOIN Opposing_Players op ON ao.opid = op.opid " +
            "), " +
            "EvaluatedAssignments AS ( " +
            "   SELECT " +
            "      *, " +
            "      CASE " +
            "         WHEN focus_raw = 'both' THEN 'MATCH (Both)' " +
            "         WHEN focus_raw = LOWER(player_unit) OR player_unit = 'Both' THEN 'MATCH' " +
            "         ELSE 'MISMATCH (' || analyst_focus || ' -> ' || player_unit || ')' " +
            "      END AS focus_alignment " +
            "   FROM AllAssignments " +
            "), " +
            "AnalystSummary AS ( " +
            "   SELECT " +
            "      st.stid, " +
            "      INITCAP(st.fname || ' ' || st.lname) || ' (#' || st.stid || ')' AS analyst_label, " +
            "      INITCAP(st.focus) AS analyst_focus, " +
            "      COUNT(ea.player_id) FILTER (WHERE ea.player_side = 'Home') AS home_reports, " +
            "      COUNT(ea.player_id) FILTER (WHERE ea.player_side = 'Away') AS away_reports, " +
            "      COUNT(ea.player_id) FILTER (WHERE ea.focus_alignment LIKE 'MATCH%') AS aligned_reports, " +
            "      COUNT(ea.player_id) FILTER (WHERE ea.focus_alignment LIKE 'MISMATCH%') AS misaligned_reports, " +
            "      COALESCE(STRING_AGG(DISTINCT ea.team_name, ', ' ORDER BY ea.team_name) FILTER (WHERE ea.player_side = 'Away'), 'None') AS opponent_teams_scouted " +
            "   FROM Statistical_Team st " +
            "   LEFT JOIN EvaluatedAssignments ea ON st.stid = ea.stid " +
            "   GROUP BY st.stid, st.fname, st.lname, st.focus " +
            "), " +
            "GameOpponentCoverage AS ( " +
            "   SELECT " +
            "      g.gid, " +
            "      CAST(g.date_of_game AS VARCHAR) AS game_date, " +
            "      INITCAP(g.away_team) AS opponent_team, " +
            "      COUNT(DISTINCT ea.player_id) AS scouted_opp_players, " +
            "      COUNT(DISTINCT ea.stid) FILTER (WHERE ea.focus_raw IN ('offensive', 'both')) AS off_analysts, " +
            "      COUNT(DISTINCT ea.stid) FILTER (WHERE ea.focus_raw IN ('defensive', 'both')) AS def_analysts, " +
            "      COALESCE(STRING_AGG(DISTINCT ea.analyst_name || ' (' || LEFT(ea.analyst_focus, 3) || ')', ', '), 'None') AS assigned_analysts " +
            "   FROM Games g " +
            "   LEFT JOIN EvaluatedAssignments ea " +
            "      ON ea.player_side = 'Away' " +
            "     AND LOWER(ea.team_name) = LOWER(g.away_team) " +
            "   GROUP BY g.gid, g.date_of_game, g.home_team, g.away_team " +
            ") " +
            "SELECT " +
            "   1 AS sec, " +
            "   stid AS ord1, " +
            "   NULL::date AS ord2, " +
            "   analyst_label AS col1, " +
            "   analyst_focus AS col2, " +
            "   CAST(home_reports AS VARCHAR) AS col3, " +
            "   CAST(away_reports AS VARCHAR) AS col4, " +
            "   aligned_reports || ' / ' || (aligned_reports + misaligned_reports) AS col5, " +
            "   opponent_teams_scouted AS col6, " +
            "   CASE " +
            "      WHEN (aligned_reports + misaligned_reports) = 0 THEN 'NO ASSIGNMENTS' " +
            "      WHEN misaligned_reports = 0 THEN 'VERIFIED (100% Aligned)' " +
            "      ELSE 'REVIEW (' || misaligned_reports || ' Mismatch)' " +
            "   END AS col7 " +
            "FROM AnalystSummary " +
            "UNION ALL " +
            "SELECT " +
            "   2 AS sec, " +
            "   gid AS ord1, " +
            "   NULL::date AS ord2, " +
            "   '#' || gid AS col1, " +
            "   game_date AS col2, " +
            "   opponent_team AS col3, " +
            "   CAST(scouted_opp_players AS VARCHAR) AS col4, " +
            "   off_analysts || ' Off / ' || def_analysts || ' Def' AS col5, " +
            "   assigned_analysts AS col6, " +
            "   CASE " +
            "      WHEN off_analysts > 0 AND def_analysts > 0 THEN 'FULL (Off & Def)' " +
            "      WHEN off_analysts > 0 THEN 'PARTIAL (Off Only)' " +
            "      WHEN def_analysts > 0 THEN 'PARTIAL (Def Only)' " +
            "      ELSE 'UNSCOUTED' " +
            "   END AS col7 " +
            "FROM GameOpponentCoverage " +
            "UNION ALL " +
            "SELECT " +
            "   3 AS sec, " +
            "   stid AS ord1, " +
            "   report_date AS ord2, " +
            "   analyst_name || ' (' || LEFT(analyst_focus, 3) || ')' AS col1, " +
            "   player_side AS col2, " +
            "   team_name AS col3, " +
            "   player_name AS col4, " +
            "   positions || ' (' || player_unit || ')' AS col5, " +
            "   CAST(report_date AS VARCHAR) AS col6, " +
            "   focus_alignment AS col7 " +
            "FROM EvaluatedAssignments " +
            "ORDER BY sec ASC, ord1 ASC, ord2 DESC NULLS LAST;";

         List<String[]> analystRows = new ArrayList<>();
         List<String[]> gameRows = new ArrayList<>();
         List<String[]> detailRows = new ArrayList<>();

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) {
               int sec = rs.getInt("sec");
               if (sec == 1) {
                  analystRows.add(new String[] {
                     rs.getString("col1"),
                     rs.getString("col2"),
                     rs.getString("col3"),
                     rs.getString("col4"),
                     rs.getString("col5"),
                     rs.getString("col6"),
                     rs.getString("col7")
                  });
               } else if (sec == 2) {
                  gameRows.add(new String[] {
                     rs.getString("col1"),
                     rs.getString("col2"),
                     rs.getString("col3"),
                     rs.getString("col4"),
                     rs.getString("col5"),
                     rs.getString("col6"),
                     rs.getString("col7")
                  });
               } else {
                  detailRows.add(new String[] {
                     rs.getString("col1"),
                     rs.getString("col2"),
                     rs.getString("col3"),
                     rs.getString("col4"),
                     rs.getString("col5"),
                     rs.getString("col6"),
                     rs.getString("col7")
                  });
               }
            }
         }

         System.out.println("[1] STATISTICAL ANALYST WORKLOAD & FOCUS VERIFICATION SUMMARY");
         printFormattedAsciiTable(
            new String[] {"Analyst", "Focus", "Team Reports", "Opp Reports", "Focus Match", "Opponent Teams Scouted", "Verification Status"},
            analystRows
         );
         System.out.println();

         System.out.println("[2] SCHEDULED GAMES & OPPONENT SCOUTING COVERAGE");
         printFormattedAsciiTable(
            new String[] {"Game", "Date", "Opponent", "Scouted", "Unit Split", "Assigned Analysts", "Coverage Status"},
            gameRows
         );
         System.out.println();

         System.out.println("[3] DETAILED SCOUTING ASSIGNMENTS (GROUPED BY ANALYST — 4 ANALYSTS PER PAGE)");
         if (detailRows.isEmpty()) {
            System.out.println("(No scouting assignments found)");
         } else {
            // Group detailRows by analyst (preserving SQL order) so we paginate cleanly 4 analysts at a time
            List<String> analystOrder = new ArrayList<>();
            List<List<String[]>> analystGroups = new ArrayList<>();
            for (String[] r : detailRows) {
               String analystBanner = r[0];
               if (analystOrder.isEmpty() || !analystOrder.get(analystOrder.size() - 1).equals(analystBanner)) {
                  analystOrder.add(analystBanner);
                  analystGroups.add(new ArrayList<>());
               }
               analystGroups.get(analystGroups.size() - 1).add(r);
            }

            String[] detailHeaders = new String[] {"Side", "Team", "Player", "Position (Unit)", "Date", "Focus Check"};
            int numCol = detailHeaders.length;
            int[] colWidths = new int[numCol];
            for (int i = 0; i < numCol; i++) {
               colWidths[i] = detailHeaders[i].length();
            }
            for (String[] r : detailRows) {
               for (int i = 0; i < numCol; i++) {
                  String val = (r[i + 1] == null) ? "NULL" : r[i + 1];
                  if (val.length() > colWidths[i]) {
                     colWidths[i] = val.length();
                  }
               }
            }

            int totalWidth = 1;
            for (int w : colWidths) totalWidth += w + 3;
            boolean useVerticalLayout = totalWidth > MAX_TERMINAL_WIDTH;

            StringBuilder border = new StringBuilder("+");
            for (int w : colWidths) {
               for (int j = 0; j < w + 2; j++) border.append("-");
               border.append("+");
            }
            String borderLine = border.toString();

            int totalAnalysts = analystOrder.size();
            final int analystChunkSize = 4;
            int reportNum = 0;

            for (int start = 0; start < totalAnalysts; start += analystChunkSize) {
               int end = Math.min(start + analystChunkSize, totalAnalysts);

               if (!useVerticalLayout) {
                  System.out.println(borderLine);
                  System.out.print("|");
                  for (int i = 0; i < numCol; i++) {
                     System.out.printf(" %-" + colWidths[i] + "s |", detailHeaders[i]);
                  }
                  System.out.println();
               }

               for (int aIdx = start; aIdx < end; aIdx++) {
                  String analystBanner = analystOrder.get(aIdx);
                  List<String[]> groupRows = analystGroups.get(aIdx);
                  int analystNum = aIdx + 1;

                  if (useVerticalLayout) {
                     System.out.println("\n================================================================================");
                     System.out.println(" >> ANALYST " + analystNum + " of " + totalAnalysts + ": " + analystBanner + " (" + groupRows.size() + " reports)");
                     System.out.println("================================================================================");
                     for (String[] r : groupRows) {
                        reportNum++;
                        System.out.println("  * Report #" + reportNum + " (" + r[5] + ") — " + r[6]);
                        System.out.printf("      %-17s : %s (%s)%n", "Player", r[3], r[4]);
                        System.out.printf("      %-17s : %s (%s)%n", "Team / Side", r[2], r[1]);
                     }
                  } else {
                     System.out.println(borderLine);
                     int innerWidth = borderLine.length() - 4;
                     System.out.printf("| %-" + innerWidth + "s |%n", ">> ANALYST " + analystNum + " of " + totalAnalysts + ": " + analystBanner + " (" + groupRows.size() + " reports)");
                     System.out.println(borderLine);
                     for (String[] r : groupRows) {
                        System.out.print("|");
                        for (int i = 0; i < numCol; i++) {
                           String val = (r[i + 1] == null) ? "NULL" : r[i + 1];
                           System.out.printf(" %-" + colWidths[i] + "s |", val);
                        }
                        System.out.println();
                     }
                  }
               }

               if (!useVerticalLayout) {
                  System.out.println(borderLine);
               }

               if (end < totalAnalysts) {
                  int nextEnd = Math.min(end + analystChunkSize, totalAnalysts);
                  System.out.println("\n--- Showing Analysts " + (start + 1) + " to " + end + " of " + totalAnalysts + " ---");
                  boolean shouldContinue = false;
                  while (true) {
                     System.out.print("Enter 1 to continue (Analysts " + (end + 1) + " to " + nextEnd + "), or 0 to go back: ");
                     try {
                        String line = in.readLine();
                        if (line == null) {
                           shouldContinue = false;
                           break;
                        }
                        int nav = Integer.parseInt(line.trim());
                        if (nav == 1) {
                           System.out.println();
                           shouldContinue = true;
                           break;
                        } else if (nav == 0) {
                           System.out.println("(Returning to Operations submenu...)");
                           shouldContinue = false;
                           break;
                        } else {
                           System.out.println("Invalid input! Please enter 1 to continue or 0 to go back.");
                        }
                     } catch (Exception e) {
                        System.out.println("Invalid input! Please enter 1 to continue or 0 to go back.");
                     }
                  }
                  if (!shouldContinue) {
                     break;
                  }
               }
            }
         }
         System.out.println("Total scouting report(s) audited: " + detailRows.size());
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }

// =========================================================================
   // QUERY 12: GAME-DAY ELIGIBILITY & UNIVERSAL CLEARANCE AUDIT
   // =========================================================================

   public static void Query12(EmbeddedSQL esql){
      try{
         System.out.println("\n==========================================================================================================");
         System.out.println("              GAME-DAY ELIGIBILITY & UNIVERSAL CLEARANCE AUDIT (80% ATTENDANCE THRESHOLD)");
         System.out.println("==========================================================================================================\n");

         String query =
            "WITH PlayerEvaluation AS ( " +
            "   SELECT " +
            "      tp.pid, " +
            "      INITCAP(tp.fname || ' ' || tp.lname) || ' (#' || COALESCE(CAST(tp.jersey_number AS VARCHAR), 'N/A') || ')' AS player_label, " +
            "      UPPER(tp.positions) AS positions, " +
            "      INITCAP(tp.regular_practice_squad) AS roster_tier, " +
            "      UPPER(tp.health_status) AS health_status, " +
            "      (SELECT COUNT(*) FROM Practices_In pi WHERE pi.pid = tp.pid) AS assigned_practices, " +
            "      (SELECT COUNT(*) FROM Practices_In pi WHERE pi.pid = tp.pid AND pi.did_practice = TRUE) AS practices_attended, " +
            "      (SELECT COUNT(*) FROM Practices_In pi WHERE pi.pid = tp.pid AND pi.did_practice = FALSE) AS practices_missed, " +
            "      (SELECT COUNT(*) FROM Works_on w WHERE w.pid = tp.pid) AS total_trainer_evals, " +
            "      (SELECT COUNT(*) FROM Works_on w WHERE w.pid = tp.pid AND w.recommends IS FALSE) AS trainer_holdouts, " +
            "      NOT EXISTS ( " +
            "         SELECT 1 " +
            "         FROM Works_on w " +
            "         WHERE w.pid = tp.pid " +
            "           AND w.recommends IS FALSE " +
            "      ) AS cleared_all_trainer_checks " +
            "   FROM Team_Players tp " +
            "), " +
            "PlayerRates AS ( " +
            "   SELECT " +
            "      *, " +
            "      CASE " +
            "         WHEN assigned_practices > 0 " +
            "            THEN ROUND((practices_attended::numeric / assigned_practices::numeric) * 100, 0) " +
            "         ELSE NULL " +
            "      END AS attended_pct, " +
            "      CASE " +
            "         WHEN assigned_practices > 0 " +
            "          AND (practices_attended::numeric / assigned_practices::numeric) < 0.80 " +
            "         THEN TRUE " +
            "         ELSE FALSE " +
            "      END AS below_80_pct_attendance " +
            "   FROM PlayerEvaluation " +
            "), " +
            "ClassifiedPlayers AS ( " +
            "   SELECT " +
            "      *, " +
            "      CASE " +
            "         WHEN LOWER(roster_tier) = 'regular' " +
            "          AND health_status = 'HEALTHY' " +
            "          AND assigned_practices > 0 " +
            "          AND NOT below_80_pct_attendance " +
            "          AND cleared_all_trainer_checks " +
            "         THEN 1 " +
            "         WHEN health_status <> 'HEALTHY' " +
            "           OR NOT cleared_all_trainer_checks " +
            "           OR below_80_pct_attendance " +
            "         THEN 2 " +
            "         WHEN LOWER(roster_tier) <> 'regular' " +
            "         THEN 3 " +
            "         ELSE 4 " +
            "      END AS category_code, " +
            "      CASE " +
            "         WHEN health_status IN ('OUT', 'IR') THEN 1 " +
            "         WHEN health_status <> 'HEALTHY' THEN 2 " +
            "         ELSE 3 " +
            "      END AS severity_order, " +
            "      CASE " +
            "         WHEN health_status IN ('OUT', 'IR') THEN 'RULED OUT (MEDICAL / TRAINER HOLDOUT)' " +
            "         WHEN health_status <> 'HEALTHY' THEN 'GAME-TIME DECISION (QUESTIONABLE)' " +
            "         ELSE 'ATTENDANCE HOLD (< 80% PRACTICE PARTICIPATION)' " +
            "      END AS severity_banner, " +
            "      TRIM(BOTH ' + ' FROM " +
            "         (CASE WHEN health_status <> 'HEALTHY' THEN 'Medical (' || health_status || ') + ' ELSE '' END) || " +
            "         (CASE WHEN NOT cleared_all_trainer_checks THEN 'Trainer Holdout + ' ELSE '' END) || " +
            "         (CASE WHEN below_80_pct_attendance THEN '< 80% Practice Participation + ' ELSE '' END) " +
            "      ) AS concise_blockers " +
            "   FROM PlayerRates " +
            ") " +
            "SELECT " +
            "   category_code, " +
            "   severity_order, " +
            "   severity_banner, " +
            "   pid, " +
            "   player_label, " +
            "   positions, " +
            "   health_status, " +
            "   CASE " +
            "      WHEN assigned_practices = 0 THEN '0 logged' " +
            "      ELSE practices_attended || '/' || assigned_practices || ' (' || attended_pct || '% attended)' " +
            "   END AS practice_attendance, " +
            "   CASE " +
            "      WHEN total_trainer_evals = 0 THEN '0/0 (N/A)' " +
            "      WHEN trainer_holdouts > 0 THEN (total_trainer_evals - trainer_holdouts) || '/' || total_trainer_evals || ' (HOLD)' " +
            "      ELSE (total_trainer_evals - trainer_holdouts) || '/' || total_trainer_evals || ' (CLEARED)' " +
            "   END AS trainer_clearance, " +
            "   CASE " +
            "      WHEN category_code = 1 THEN 'CLEARED FOR GAME DAY' " +
            "      ELSE concise_blockers " +
            "   END AS audit_status " +
            "FROM ClassifiedPlayers " +
            "ORDER BY category_code ASC, severity_order ASC, pid ASC;";

         List<String[]> clearedRows = new ArrayList<>();
         List<String[]> flaggedRows = new ArrayList<>();
         int practiceSquadCount = 0;
         int unloggedActiveCount = 0;

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) {
               int cat = rs.getInt("category_code");
               if (cat == 1) {
                  clearedRows.add(new String[] {
                     rs.getString("player_label"),
                     rs.getString("positions"),
                     rs.getString("health_status"),
                     rs.getString("practice_attendance"),
                     rs.getString("trainer_clearance"),
                     rs.getString("audit_status")
                  });
               } else if (cat == 2) {
                  flaggedRows.add(new String[] {
                     rs.getString("severity_banner"),
                     rs.getString("player_label"),
                     rs.getString("positions"),
                     rs.getString("health_status"),
                     rs.getString("practice_attendance"),
                     rs.getString("trainer_clearance"),
                     rs.getString("audit_status")
                  });
               } else if (cat == 3) {
                  practiceSquadCount++;
               } else {
                  unloggedActiveCount++;
               }
            }
         }

         int totalEvaluated = clearedRows.size() + flaggedRows.size() + practiceSquadCount + unloggedActiveCount;

         System.out.println("[1] ROSTER ELIGIBILITY OVERVIEW (" + totalEvaluated + " TOTAL PLAYERS AUDITED)");
         List<String[]> summaryRows = new ArrayList<>();
         summaryRows.add(new String[] {"Game-Day Cleared (Active + Healthy + >=80% Attended + 0 Holdouts)", String.valueOf(clearedRows.size())});
         summaryRows.add(new String[] {"Flagged / Held Out (Injury, Trainer Holdout, or <80% Attended)", String.valueOf(flaggedRows.size())});
         summaryRows.add(new String[] {"Active Roster — Pending Practice Log (Healthy, 0 Logs)", String.valueOf(unloggedActiveCount)});
         summaryRows.add(new String[] {"Practice Squad (Ineligible for 53-Man Game-Day Activation)", String.valueOf(practiceSquadCount)});
         printFormattedAsciiTable(
            new String[] {"Eligibility Classification", "Count"},
            summaryRows
         );
         System.out.println();

         System.out.println("[2] CLEARED GAME-DAY PLAYERS (>= 80% PRACTICE PARTICIPATION & 100% TRAINER CLEARANCE)");
         printFormattedAsciiTable(
            new String[] {"Player", "Pos", "Health", "Practices", "Trainer Evals", "Status"},
            clearedRows
         );
         System.out.println();

         System.out.println("[3] FLAGGED / HELD-OUT PLAYERS (GROUPED BY SEVERITY TIER)");
         if (flaggedRows.isEmpty()) {
            System.out.println("(No flagged players)");
         } else {
            String[] headers = new String[] {"Player", "Pos", "Health", "Practices", "Trainer Evals", "Holdout Trigger(s)"};
            int numCol = headers.length;
            int[] colWidths = new int[numCol];
            for (int i = 0; i < numCol; i++) {
               colWidths[i] = headers[i].length();
            }
            for (String[] r : flaggedRows) {
               for (int i = 0; i < numCol; i++) {
                  String val = (r[i + 1] == null) ? "NULL" : r[i + 1];
                  if (val.length() > colWidths[i]) {
                     colWidths[i] = val.length();
                  }
               }
            }

            int totalWidth = 1;
            for (int w : colWidths) totalWidth += w + 3;

            if (totalWidth > MAX_TERMINAL_WIDTH) {
               String currentTier = "";
               for (String[] r : flaggedRows) {
                  String tier = r[0];
                  if (!tier.equals(currentTier)) {
                     currentTier = tier;
                     System.out.println("\n================================================================================");
                     System.out.println(" >> " + tier);
                     System.out.println("================================================================================");
                  }
                  System.out.println("  * " + r[1] + " (" + r[2] + ") — Health: " + r[3]);
                  System.out.printf("      %-19s : %s%n", "Practices", r[4]);
                  System.out.printf("      %-19s : %s%n", "Trainer Evals", r[5]);
                  System.out.printf("      %-19s : %s%n", "Holdout Trigger(s)", r[6]);
               }
            } else {
               StringBuilder border = new StringBuilder("+");
               for (int w : colWidths) {
                  for (int j = 0; j < w + 2; j++) border.append("-");
                  border.append("+");
               }
               String borderLine = border.toString();

               System.out.println(borderLine);
               System.out.print("|");
               for (int i = 0; i < numCol; i++) {
                  System.out.printf(" %-" + colWidths[i] + "s |", headers[i]);
               }
               System.out.println();
               System.out.println(borderLine);

               String currentTier = "";
               for (String[] r : flaggedRows) {
                  String tier = r[0];
                  if (!tier.equals(currentTier)) {
                     if (!currentTier.isEmpty()) {
                        System.out.println(borderLine);
                     }
                     currentTier = tier;
                     int innerWidth = borderLine.length() - 4;
                     System.out.printf("| %-" + innerWidth + "s |%n", ">> " + tier);
                     System.out.println(borderLine);
                  }
                  System.out.print("|");
                  for (int i = 0; i < numCol; i++) {
                     String val = (r[i + 1] == null) ? "NULL" : r[i + 1];
                     System.out.printf(" %-" + colWidths[i] + "s |", val);
                  }
                  System.out.println();
               }
               System.out.println(borderLine);
            }
         }
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }

   // =========================================================================
   // QUERY 13: ROSTER VALUE & PERFORMANCE RANKING BY UNIT (TOP & BOTTOM TIERS)
   // =========================================================================

   private static boolean printUnitLeaderboardCardList(String unitTitle, List<String[]> rows, int[] globalDisplayed, int totalAllUnits) {
      System.out.println("--------------------------------------------------------------------------------");
      System.out.println(" " + unitTitle + " (" + rows.size() + " PLAYERS)");
      System.out.println("--------------------------------------------------------------------------------");
      if (rows.isEmpty()) {
         System.out.println("(No records found)\n");
         return true;
      }
      final int chunkSize = 8;
      for (int i = 0; i < rows.size(); i++) {
         String[] r = rows.get(i);
         System.out.println("================================================================================");
         System.out.println(" " + r[0] + "  |  " + r[1] + "  |  " + r[8]);
         System.out.println("================================================================================");
         System.out.printf("  %-18s : %s%n", "unit_rank", r[0]);
         System.out.printf("  %-18s : %s%n", "player", r[1]);
         System.out.printf("  %-18s : %s%n", "positions", r[2]);
         System.out.printf("  %-18s : %s%n", "salary", r[3]);
         System.out.printf("  %-18s : %s%n", "snaps_played", r[4]);
         System.out.printf("  %-18s : %s%n", "impact_score", r[5]);
         System.out.printf("  %-18s : %s%n", "pts_per_million", r[6]);
         System.out.printf("  %-18s : %s%n", "key_stats", r[7]);
         System.out.printf("  %-18s : %s%n%n", "evaluation_tier", r[8]);

         globalDisplayed[0]++;
         if (globalDisplayed[0] % chunkSize == 0 && globalDisplayed[0] < totalAllUnits) {
            int nextStart = globalDisplayed[0] + 1;
            int nextEnd = Math.min(globalDisplayed[0] + chunkSize, totalAllUnits);
            System.out.println("--- Showing Records " + (globalDisplayed[0] - chunkSize + 1) + " to " + globalDisplayed[0] + " of " + totalAllUnits + " ---");
            boolean shouldContinue = false;
            while (true) {
               System.out.print("Enter 1 to continue (Records " + nextStart + " to " + nextEnd + "), or 0 to stop: ");
               try {
                  String line = in.readLine();
                  if (line == null) {
                     shouldContinue = false;
                     break;
                  }
                  int nav = Integer.parseInt(line.trim());
                  if (nav == 1) {
                     System.out.println();
                     shouldContinue = true;
                     break;
                  } else if (nav == 0) {
                     System.out.println("(Stopped displaying remaining records)");
                     shouldContinue = false;
                     break;
                  } else {
                     System.out.println("Invalid input! Please enter 1 to continue or 0 to stop.");
                  }
               } catch (Exception e) {
                  System.out.println("Invalid input! Please enter 1 to continue or 0 to stop.");
               }
            }
            if (!shouldContinue) {
               return false;
            }
         }
      }
      return true;
   }

   public static void Query13(EmbeddedSQL esql){
      try{
         System.out.println("\n================================================================================");
         System.out.println("    ROSTER VALUE & PERFORMANCE RANKING BY UNIT (DENSE_RANK & CAP EFFICIENCY)");
         System.out.println("================================================================================\n");

         String query =
            "WITH UnitProduction AS ( " +
            "   SELECT " +
            "      'OFFENSE' AS unit, " +
            "      1 AS unit_order, " +
            "      tp.pid, " +
            "      INITCAP(tp.fname || ' ' || tp.lname) || ' (#' || COALESCE(CAST(tp.jersey_number AS VARCHAR), 'N/A') || ')' AS player_label, " +
            "      UPPER(tp.positions) AS positions, " +
            "      COALESCE(tp.salary, 0)::numeric(14,2) AS salary, " +
            "      osh.snaps_played, " +
            "      ROUND(( " +
            "         (osh.passing_yards * 0.04) + " +
            "         (osh.rushing_yards * 0.10) + " +
            "         (osh.receiving_yards * 0.10) + " +
            "         (osh.catches * 0.50) + " +
            "         (osh.blocking_attempts * 0.15) - " +
            "         (osh.sacks_allowed * 2.0) - " +
            "         (osh.pressures_allowed * 0.5) - " +
            "         (osh.fumbles * 3.0) - " +
            "         (osh.penalties * 1.5) " +
            "      )::numeric, 1) AS impact_score, " +
            "      (osh.passing_yards + osh.rushing_yards + osh.receiving_yards) || ' yds | ' || " +
            "      osh.blocking_attempts || ' blk | ' || osh.fumbles || ' fum' AS key_stats " +
            "   FROM Team_Players tp " +
            "   JOIN Offensive_Stats_Home osh ON tp.pid = osh.pid " +
            "   UNION ALL " +
            "   SELECT " +
            "      'DEFENSE' AS unit, " +
            "      2 AS unit_order, " +
            "      tp.pid, " +
            "      INITCAP(tp.fname || ' ' || tp.lname) || ' (#' || COALESCE(CAST(tp.jersey_number AS VARCHAR), 'N/A') || ')' AS player_label, " +
            "      UPPER(tp.positions) AS positions, " +
            "      COALESCE(tp.salary, 0)::numeric(14,2) AS salary, " +
            "      dsh.snaps_played, " +
            "      ROUND(( " +
            "         (dsh.tackles * 1.0) + " +
            "         (dsh.sacks * 4.0) + " +
            "         (dsh.pressures * 0.75) + " +
            "         (dsh.pass_deflections * 2.0) + " +
            "         (dsh.interceptions * 5.0) + " +
            "         (dsh.fumbles_forced * 3.5) + " +
            "         (dsh.fumbles_recovered * 3.0) - " +
            "         (dsh.penalties * 1.5) " +
            "      )::numeric, 1) AS impact_score, " +
            "      dsh.tackles || ' tkl | ' || dsh.sacks || ' sck | ' || " +
            "      dsh.interceptions || ' int | ' || dsh.pass_deflections || ' pd' AS key_stats " +
            "   FROM Team_Players tp " +
            "   JOIN Defensive_Stats_Home dsh ON tp.pid = dsh.pid " +
            "   UNION ALL " +
            "   SELECT " +
            "      'SPECIAL TEAMS' AS unit, " +
            "      3 AS unit_order, " +
            "      tp.pid, " +
            "      INITCAP(tp.fname || ' ' || tp.lname) || ' (#' || COALESCE(CAST(tp.jersey_number AS VARCHAR), 'N/A') || ')' AS player_label, " +
            "      UPPER(tp.positions) AS positions, " +
            "      COALESCE(tp.salary, 0)::numeric(14,2) AS salary, " +
            "      sth.snaps_played, " +
            "      ROUND(( " +
            "         (sth.field_goals_made * 3.0) - " +
            "         ((sth.field_goal_attempts - sth.field_goals_made) * 2.0) + " +
            "         (sth.extra_points_made * 1.0) + " +
            "         (sth.punt_yards * 0.03) + " +
            "         (sth.punts_blocked * 5.0) + " +
            "         ((sth.kick_return_yards + sth.punt_return_yards) * 0.08) - " +
            "         (sth.penalties * 1.5) " +
            "      )::numeric, 1) AS impact_score, " +
            "      sth.field_goals_made || '/' || sth.field_goal_attempts || ' FG | ' || " +
            "      (sth.kick_return_yards + sth.punt_return_yards) || ' ret yds | ' || " +
            "      sth.punt_yards || ' punt yds' AS key_stats " +
            "   FROM Team_Players tp " +
            "   JOIN Special_Teams_Stats_Home sth ON tp.pid = sth.pid " +
            "), " +
            "RankedPlayers AS ( " +
            "   SELECT " +
            "      *, " +
            "      CASE " +
            "         WHEN salary > 0 THEN ROUND((impact_score / (salary / 1000000.0))::numeric, 2) " +
            "         ELSE NULL " +
            "      END AS pts_per_million, " +
            "      COUNT(*) OVER (PARTITION BY unit) AS unit_size, " +
            "      DENSE_RANK() OVER (PARTITION BY unit ORDER BY impact_score DESC, snaps_played DESC) AS perf_rank_desc, " +
            "      DENSE_RANK() OVER (PARTITION BY unit ORDER BY impact_score ASC, salary DESC) AS perf_rank_asc, " +
            "      DENSE_RANK() OVER ( " +
            "         PARTITION BY unit " +
            "         ORDER BY CASE WHEN salary > 0 THEN (impact_score / (salary / 1000000.0)) ELSE -999999 END DESC " +
            "      ) AS cap_value_rank " +
            "   FROM UnitProduction " +
            ") " +
            "SELECT " +
            "   1 AS sec, " +
            "   unit_order, " +
            "   perf_rank_desc AS sort_rank, " +
            "   pid, " +
            "   unit, " +
            "   '#' || perf_rank_desc || ' of ' || unit_size AS col1, " +
            "   player_label AS col2, " +
            "   positions AS col3, " +
            "   '$' || TO_CHAR(salary, 'FM999,999,990') AS col4, " +
            "   CAST(snaps_played AS VARCHAR) AS col5, " +
            "   CAST(impact_score AS VARCHAR) AS col6, " +
            "   COALESCE(CAST(pts_per_million AS VARCHAR), 'N/A') || ' (#' || cap_value_rank || ')' AS col7, " +
            "   key_stats AS col8, " +
            "   CASE " +
            "      WHEN perf_rank_desc = 1 THEN 'UNIT MVP (HIGHEST PERFORMER)' " +
            "      WHEN perf_rank_asc = 1 AND unit_size > 1 THEN 'LOWEST PERFORMER (ROSTER BUBBLE)' " +
            "      WHEN perf_rank_desc <= 2 AND unit_size >= 4 THEN 'TOP PERFORMER' " +
            "      WHEN perf_rank_asc = 2 AND unit_size >= 5 THEN 'DEPTH WATCH' " +
            "      ELSE 'Solid Contributor' " +
            "   END AS col9 " +
            "FROM RankedPlayers " +
            "UNION ALL " +
            "SELECT " +
            "   2 AS sec, " +
            "   unit_order, " +
            "   CASE WHEN perf_rank_desc = 1 THEN 1 ELSE 2 END AS sort_rank, " +
            "   pid, " +
            "   unit, " +
            "   CASE WHEN perf_rank_desc = 1 THEN 'HIGHEST PERFORMER' ELSE 'LOWEST PERFORMER' END AS col1, " +
            "   player_label || ' (' || positions || ')' AS col2, " +
            "   CAST(impact_score AS VARCHAR) AS col3, " +
            "   '$' || TO_CHAR(salary, 'FM999,999,990') AS col4, " +
            "   COALESCE(CAST(pts_per_million AS VARCHAR), 'N/A') AS col5, " +
            "   key_stats AS col6, " +
            "   '' AS col7, '' AS col8, '' AS col9 " +
            "FROM RankedPlayers " +
            "WHERE perf_rank_desc = 1 OR (perf_rank_asc = 1 AND unit_size > 1) " +
            "ORDER BY sec ASC, unit_order ASC, sort_rank ASC, pid ASC;";

         List<String[]> highlightRows = new ArrayList<>();
         List<String[]> offRows = new ArrayList<>();
         List<String[]> defRows = new ArrayList<>();
         List<String[]> stRows = new ArrayList<>();

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) {
               int sec = rs.getInt("sec");
               String unit = rs.getString("unit");
               if (sec == 2) {
                  highlightRows.add(new String[] {
                     unit,
                     rs.getString("col1"),
                     rs.getString("col2"),
                     rs.getString("col3"),
                     rs.getString("col4"),
                     rs.getString("col5"),
                     rs.getString("col6")
                  });
               } else {
                  String[] row = new String[] {
                     rs.getString("col1"),
                     rs.getString("col2"),
                     rs.getString("col3"),
                     rs.getString("col4"),
                     rs.getString("col5"),
                     rs.getString("col6"),
                     rs.getString("col7"),
                     rs.getString("col8"),
                     rs.getString("col9")
                  };
                  if ("OFFENSE".equals(unit)) offRows.add(row);
                  else if ("DEFENSE".equals(unit)) defRows.add(row);
                  else stRows.add(row);
               }
            }
         }

         System.out.println("[1] UNIT EXTREMES: HIGHEST- & LOWEST-PERFORMING PLAYERS PER UNIT");
         printFormattedAsciiTable(
            new String[] {"Unit", "Tier", "Player", "Impact Score", "Cap Hit", "Pts / $1M", "Production Summary"},
            highlightRows
         );
         System.out.println();

         int totalEvaluations = offRows.size() + defRows.size() + stRows.size();
         int[] globalDisplayed = new int[] { 0 };
         if (printUnitLeaderboardCardList("[2A] OFFENSE LEADERBOARD & CAP EFFICIENCY RANKING", offRows, globalDisplayed, totalEvaluations)) {
            if (printUnitLeaderboardCardList("[2B] DEFENSE LEADERBOARD & CAP EFFICIENCY RANKING", defRows, globalDisplayed, totalEvaluations)) {
               printUnitLeaderboardCardList("[2C] SPECIAL TEAMS LEADERBOARD & CAP EFFICIENCY RANKING", stRows, globalDisplayed, totalEvaluations);
            }
         }
         System.out.println("Total unit stat evaluations: " + totalEvaluations +
                            " (Offense: " + offRows.size() + ", Defense: " + defRows.size() + ", Special Teams: " + stRows.size() + ")");
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }


   // =========================================================================
   // QUERY 14: COMPLETE TEAM PLAYERS & CUMULATIVE STATS REPORT (ALL UNITS)
   // =========================================================================

   public static void Query14(EmbeddedSQL esql){
      try{
         System.out.println("\n================================================================================");
         System.out.println("           COMPLETE TEAM PLAYERS & CUMULATIVE STATS REPORT (ALL UNITS)");
         System.out.println("================================================================================\n");

         // LEFT JOINs Team_Players with Offensive_Stats_Home, Defensive_Stats_Home, and
         // Special_Teams_Stats_Home so every roster player is displayed alongside all
         // recorded stats across every unit (showing clear defaults where a player has no
         // stats in a given unit). Uses vertical card formatting so lines never wrap.
         String query =
            "SELECT " +
            "   tp.pid AS player_id, " +
            "   INITCAP(tp.fname || ' ' || tp.lname) AS player_name, " +
            "   COALESCE('#' || CAST(tp.jersey_number AS VARCHAR), 'N/A') AS jersey_number, " +
            "   UPPER(tp.positions) AS positions, " +
            "   INITCAP(tp.regular_practice_squad) AS roster_tier, " +
            "   UPPER(tp.health_status) AS health_status, " +
            "   COALESCE(CAST(tp.age AS VARCHAR), 'N/A') AS age, " +
            "   COALESCE(CAST(tp.experience AS VARCHAR) || ' yrs', 'N/A') AS experience, " +
            "   COALESCE('$' || TO_CHAR(tp.salary, 'FM999,999,990.00'), 'N/A') AS salary, " +
            "   COALESCE(NULLIF(TRIM(BOTH ', ' FROM " +
            "      (CASE WHEN osh.pid IS NOT NULL THEN 'Offense, ' ELSE '' END) || " +
            "      (CASE WHEN dsh.pid IS NOT NULL THEN 'Defense, ' ELSE '' END) || " +
            "      (CASE WHEN sth.pid IS NOT NULL THEN 'Special Teams, ' ELSE '' END) " +
            "   ), ''), 'None') AS active_stat_units, " +
            "   (COALESCE(osh.snaps_played, 0) + COALESCE(dsh.snaps_played, 0) + COALESCE(sth.snaps_played, 0)) AS total_snaps_all_units, " +
            "   CASE " +
            "      WHEN osh.pid IS NULL THEN 'No offensive stats recorded' " +
            "      ELSE 'Snaps: ' || COALESCE(osh.snaps_played, 0) || " +
            "           '; Pass: ' || COALESCE(osh.completions, 0) || '/' || COALESCE(osh.passing_attempts, 0) || ' (' || COALESCE(osh.passing_yards, 0) || ' yds)' || " +
            "           '; Rush: ' || COALESCE(osh.rushing_attempts, 0) || ' att (' || COALESCE(osh.rushing_yards, 0) || ' yds)' || " +
            "           '; Rec: ' || COALESCE(osh.catches, 0) || '/' || COALESCE(osh.targets, 0) || ' (' || COALESCE(osh.receiving_yards, 0) || ' yds)' || " +
            "           '; Blk: ' || COALESCE(osh.blocking_attempts, 0) || ' (Sacks Allow: ' || COALESCE(osh.sacks_allowed, 0) || ', Press: ' || COALESCE(osh.pressures_allowed, 0) || ', Yds Behind: ' || COALESCE(osh.yards_gained_behind, 0) || ')' || " +
            "           '; Fum: ' || COALESCE(osh.fumbles, 0) || ' | Pen: ' || COALESCE(osh.penalties, 0) " +
            "   END AS offensive_stats, " +
            "   CASE " +
            "      WHEN dsh.pid IS NULL THEN 'No defensive stats recorded' " +
            "      ELSE 'Snaps: ' || COALESCE(dsh.snaps_played, 0) || " +
            "           '; Tkl: ' || COALESCE(dsh.tackles, 0) || ' | Sacks: ' || COALESCE(dsh.sacks, 0) || ' | Press: ' || COALESCE(dsh.pressures, 0) || " +
            "           '; PD: ' || COALESCE(dsh.pass_deflections, 0) || ' | INT: ' || COALESCE(dsh.interceptions, 0) || " +
            "           '; FF: ' || COALESCE(dsh.fumbles_forced, 0) || ' | FR: ' || COALESCE(dsh.fumbles_recovered, 0) || ' | Pen: ' || COALESCE(dsh.penalties, 0) " +
            "   END AS defensive_stats, " +
            "   CASE " +
            "      WHEN sth.pid IS NULL THEN 'No special teams stats recorded' " +
            "      ELSE 'Snaps: ' || COALESCE(sth.snaps_played, 0) || " +
            "           '; FG: ' || COALESCE(sth.field_goals_made, 0) || '/' || COALESCE(sth.field_goal_attempts, 0) || " +
            "           COALESCE(' (Lengths: ' || NULLIF(ARRAY_TO_STRING(sth.field_goal_kick_lengths, ', '), '') || ')', '') || " +
            "           '; XP: ' || COALESCE(sth.extra_points_made, 0) || '/' || COALESCE(sth.extra_point_attempts, 0) || " +
            "           '; Punts: ' || COALESCE(sth.punt_attempts, 0) || ' (' || COALESCE(sth.punt_yards, 0) || ' yds, Blk: ' || COALESCE(sth.punts_blocked, 0) || ')' || " +
            "           '; Ret: ' || COALESCE(sth.kick_return_yards, 0) || ' KR / ' || COALESCE(sth.punt_return_yards, 0) || ' PR yds | Pen: ' || COALESCE(sth.penalties, 0) " +
            "   END AS special_teams_stats " +
            "FROM Team_Players tp " +
            "LEFT JOIN Offensive_Stats_Home osh ON tp.pid = osh.pid " +
            "LEFT JOIN Defensive_Stats_Home dsh ON tp.pid = dsh.pid " +
            "LEFT JOIN Special_Teams_Stats_Home sth ON tp.pid = sth.pid " +
            "ORDER BY tp.pid ASC;";

         try (Statement stmt = esql.getConnection().createStatement();
              ResultSet rs = stmt.executeQuery(query)) {
            int rowCount = printDetailedResultSet(rs);
            System.out.println("\ntotal team player(s): " + rowCount);
         }
      }catch(Exception e){
         System.err.println(e.getMessage());
      }
   }

}
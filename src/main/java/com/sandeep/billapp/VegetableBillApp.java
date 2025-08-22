package com.sandeep.billapp;

import javax.swing.*;
import javax.swing.table.*;
import javax.swing.event.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.sql.*;


import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import com.itextpdf.text.Rectangle;


public class VegetableBillApp extends JFrame {
    private DefaultTableModel model;
    private JTable table;
    private JTextField oldBalanceField, hamaliField, bardanField;
    private JTextField toNameField, dateField;
    private JComboBox billNoField;
    
    private JTextField amountField, otherField, billAmountField, totalField, receivedField;
    private JButton addReceivedBtn;
    private JPanel summaryPanel;
    
   

    public VegetableBillApp() {
        setTitle("Vegetable Bill App");
        setSize(1100, 650);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        
        ImageIcon icon = new ImageIcon(getClass().getResource("/app_icon.png"));
        setIconImage(icon.getImage());

        // Table Columns
        String[] columns = {"S.No", "Select", "Vegetable", "Qty", "Rate", "Amount", "Weight"};
        model = new DefaultTableModel(null, columns) {
            public Class<?> getColumnClass(int column) {
                if (column == 1) return Boolean.class;
                return String.class;
            }
            public boolean isCellEditable(int row, int col) {
                return col != 0; // Serial number not editable
            }
        };

        table = new JTable(model);
        table.setRowHeight(25);
        
        
     // Formula column as toggle button
        TableColumn formulaCol = table.getColumnModel().getColumn(6);
        formulaCol.setCellRenderer(new ToggleButtonRenderer());
        formulaCol.setCellEditor(new ToggleButtonEditor());


     

        
        JScrollPane scrollPane = new JScrollPane(table);

        oldBalanceField = new JTextField("0", 15);
        hamaliField = new JTextField("0", 15);
        bardanField = new JTextField("0", 15);
        toNameField = new JTextField(30);
        
     // Bill No dropdown (1–20 with "No Select")
        String[] billOptions = new String[21];
        billOptions[0] = "No Select";
        for (int i = 1; i <= 20; i++) {
            billOptions[i] = String.valueOf(i);
        }
        
        billNoField = new JComboBox<>(billOptions);
        
     // Auto-load old balance when bill no changes
        billNoField.addActionListener(e -> {
            try {
            	String selected = (String) billNoField.getSelectedItem();
            	if (selected == null || selected.equals("No Select")) {
            	    JOptionPane.showMessageDialog(this, "Please select a Bill No before saving!");
            	    return; // stop save if not selected
            	}
            	int billNo = Integer.parseInt(selected);

            } catch (NumberFormatException ex) {
                oldBalanceField.setText("0");
            }
        });


        // Date field with default current date
        dateField = new JTextField(new SimpleDateFormat("dd/MM/yyyy").format(new Date()), 15);

        // Top Panel
        JPanel topPanel = new JPanel(new GridLayout(2, 1, 5, 5));

        JPanel line1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        line1.add(new JLabel("To:"));
        line1.add(toNameField);
        line1.add(new JLabel("Bill No:"));
        line1.add(billNoField);
        
        billNoField.addActionListener(e -> {
            String sel = (String) billNoField.getSelectedItem();
            if (sel != null && !sel.equals("No Select")) {
                int billNo = Integer.parseInt(sel);
                loadOldBalance(billNo);   // <-- this must run
            } else {
                oldBalanceField.setText("0");
            }
        });

        line1.add(new JLabel("Date:"));
        line1.add(dateField);

        JPanel line2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        line2.add(new JLabel("Old Balance:"));
        line2.add(oldBalanceField);
        line2.add(new JLabel("Hamali:"));
        line2.add(hamaliField);
        line2.add(new JLabel("Bardan:"));
        line2.add(bardanField);

        topPanel.add(line1);
        topPanel.add(line2);

        // Buttons
        JButton addRowBtn = new JButton("Add Row(s)");
        JButton removeRowBtn = new JButton("Remove Selected");
        JButton exportBtn = new JButton("Export to PDF");
        JButton submitBtn = new JButton("Submit Data");
        JButton clearBtn = new JButton("New Bill");

        addRowBtn.addActionListener(e -> {
            String input = JOptionPane.showInputDialog(this, "Enter number of rows to add:", "Add Rows", JOptionPane.QUESTION_MESSAGE);
            try {
                int rows = Integer.parseInt(input);
                for (int i = 0; i < rows; i++) {
                	model.addRow(new Object[]{"", false, "", "", "", "", "kg"});
                }
                updateSerialNumbers();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Invalid number.");
            }
        });

        removeRowBtn.addActionListener(e -> {
            for (int i = model.getRowCount() - 1; i >= 0; i--) {
                if (Boolean.TRUE.equals(model.getValueAt(i, 1))) {
                    model.removeRow(i);
                }
            }
            updateSerialNumbers();
            updateSummaryFields();
        });

        clearBtn.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(this, "Start a new bill?", "Confirm", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                model.setRowCount(0);
                oldBalanceField.setText("0");
                hamaliField.setText("0");
                bardanField.setText("0");
                toNameField.setText("");
                dateField.setText(new SimpleDateFormat("dd/MM/yyyy").format(new Date()));
                
                String selected = (String) billNoField.getSelectedItem();
                if (selected != null && !selected.equals("No Select")) {
                    int nextBillNo = Integer.parseInt(selected) + 1;
                    if (nextBillNo <= 20) {
                    	billNoField.setSelectedItem(String.valueOf(nextBillNo));
                        loadOldBalance(nextBillNo);
                    } else {
                    	billNoField.setSelectedItem("No Select"); // reset if > 20
                        oldBalanceField.setText("0");
                    }
                } else {
                	billNoField.setSelectedItem("1"); // start from 1
                    loadOldBalance(1);
                }

                updateSerialNumbers();
                updateSummaryFields();
            }
        });

        // Calculation on edit
        table.getDefaultEditor(Object.class).addCellEditorListener(new CellEditorListener() {
            public void editingStopped(ChangeEvent e) {
                int row = table.getSelectedRow();
                if (row < 0 || row >= model.getRowCount()) return;
                try {
                    Object qtyObj = model.getValueAt(row, 3);
                    Object rateObj = model.getValueAt(row, 4);
                    Object formulaObj = model.getValueAt(row, 6);
                    if (qtyObj == null || rateObj == null || formulaObj == null) return;
                    double qty = Double.parseDouble(qtyObj.toString());
                    double rate = Double.parseDouble(rateObj.toString());
                    String formula = formulaObj.toString();
                    
                    double amt;
                    if ("per piece".equalsIgnoreCase(formula)) {
                        amt = (qty * rate) / 10;   // per piece logic
                    } else {
                        amt =  qty * rate;   // kg logic (same now, but you can tweak if needed)
                   
                    }
                    
                    model.setValueAt(String.format("%.2f", amt), row, 5);
                    updateSummaryFields();
                } catch (Exception ignored) {}
            }
            public void editingCanceled(ChangeEvent e) {}
        });

        exportBtn.addActionListener(e -> {
            try {
                exportPDF();
                JOptionPane.showMessageDialog(this, "PDF And JPG exported to Downloads.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Export Error: " + ex.getMessage());
                ex.printStackTrace();
            }
        });

        submitBtn.addActionListener(e -> {
            try {
                saveToDatabase();
                JOptionPane.showMessageDialog(this, "Data Submitted!..");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Failed To Save Data Check Once Again: " + ex.getMessage());
                ex.printStackTrace();
            }
        });

        // Summary Panel
        amountField = new JTextField("0");
        otherField = new JTextField("0");
        billAmountField = new JTextField("0");
        totalField = new JTextField("0");
        receivedField = new JTextField("0");

        // All summary fields editable now
        amountField.setEditable(true);
        otherField.setEditable(true);
        billAmountField.setEditable(true);
        totalField.setEditable(true);
        receivedField.setEditable(true);

        summaryPanel = new JPanel(new GridLayout(3, 4, 10, 5));
        summaryPanel.setBorder(BorderFactory.createTitledBorder("Summary"));

        summaryPanel.add(new JLabel("Amount:"));
        summaryPanel.add(amountField);
        summaryPanel.add(new JLabel("Other (8%):"));
        summaryPanel.add(otherField);
        summaryPanel.add(new JLabel("Bill Amount:"));
        summaryPanel.add(billAmountField);
        summaryPanel.add(new JLabel("TOTAL:"));
        summaryPanel.add(totalField);

        // Received field initially hidden
        summaryPanel.add(new JLabel("Received:"));
        summaryPanel.add(receivedField);
        receivedField.setVisible(false);

        // Button to show Received input
        addReceivedBtn = new JButton("Add Received Input");
        addReceivedBtn.addActionListener(e -> {
            receivedField.setVisible(true);
            summaryPanel.revalidate();
            summaryPanel.repaint();
        });
        summaryPanel.add(addReceivedBtn);

        // Button Panel
        JPanel buttonPanel = new JPanel();
        buttonPanel.add(addRowBtn);
        buttonPanel.add(removeRowBtn);
        buttonPanel.add(exportBtn);
        buttonPanel.add(submitBtn);
        buttonPanel.add(clearBtn);

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.add(scrollPane, BorderLayout.CENTER);
        centerPanel.add(summaryPanel, BorderLayout.SOUTH);

        JPanel southPanel = new JPanel(new BorderLayout());
        southPanel.add(buttonPanel, BorderLayout.NORTH);
        southPanel.add(new JLabel("Developed by Rohit Redekar", SwingConstants.CENTER), BorderLayout.SOUTH);

        add(topPanel, BorderLayout.NORTH);
        add(centerPanel, BorderLayout.CENTER);
        add(southPanel, BorderLayout.SOUTH);

        setVisible(true);
    }
    
    
    
    
    private void updateSerialNumbers() {
        for (int i = 0; i < model.getRowCount(); i++) {
            model.setValueAt(String.valueOf(i + 1), i, 0);
        }
    }

    private void updateSummaryFields() {
        double total = 0;
        for (int i = 0; i < model.getRowCount(); i++) {
            Object val = model.getValueAt(i, 5);
            if (val != null && !val.toString().isEmpty()) {
                try {
                    total += Double.parseDouble(val.toString());
                } catch (NumberFormatException ignored) {}
            }
        }
        double other = total * 0.08;
        double hamali = parseDouble(hamaliField.getText());
        double bardan = parseDouble(bardanField.getText());
        double billAmount = total + other + hamali + bardan;
        double oldBal = parseDouble(oldBalanceField.getText());
        double received = parseDouble(receivedField.getText());
        double finalTotal = billAmount + oldBal - received;

        amountField.setText(String.format("%.2f", total));
        otherField.setText(String.format("%.2f", other));
        billAmountField.setText(String.format("%.2f", billAmount));
        totalField.setText(String.format("%.2f", finalTotal));
    }

    private double parseDouble(String str) {
        try {
            return Double.parseDouble(str);
        } catch (Exception e) {
            return 0;
        }
    }

    private void saveToDatabase() throws Exception {
        Connection conn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/vegetables", "root", "root");

        Statement stmt = conn.createStatement();

        // ✅ Ensure table exists
        stmt.execute("CREATE TABLE IF NOT EXISTS vegetables (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "toName VARCHAR(100), " +
                "bill_no INT, " +
                "bill_date DATE, " +
                "amount DOUBLE, " +
                "old_balance DOUBLE, " +      
                "bill_amount DOUBLE, "+
                "total DOUBLE, " +
                "received DOUBLE)");

        String selected = (String) billNoField.getSelectedItem();
        if (selected == null || selected.equals("No Select")) {
            JOptionPane.showMessageDialog(this, "Please select a Bill No before saving!");
            return; // stop save
        }
        int billNo = Integer.parseInt(selected);
        String toName = toNameField.getText().trim();

        // ✅ Get last carried forward balance
        double prevBalance = 0;
        PreparedStatement balStmt = conn.prepareStatement(
            "SELECT (old_balance + total - received) AS closing_balance " +
            "FROM vegetables ORDER BY bill_no DESC LIMIT 1"
        );
        ResultSet rs = balStmt.executeQuery();
        if (rs.next()) {
            prevBalance = rs.getDouble("closing_balance");
        }

        // ✅ Current bill values
        double amount = parseDouble(amountField.getText());   // bill items
        double received = parseDouble(receivedField.getText());
        double bill_amount = parseDouble(billAmountField.getText());
        double old_balance = parseDouble(oldBalanceField.getText());

        // ✅ Calculate totals
        double total = old_balance + bill_amount - received;    // old balance + new bill
        double closingBalance = total;

        // ✅ Insert record
        PreparedStatement ps = conn.prepareStatement(
            "INSERT INTO vegetables (bill_no, bill_date, toname, amount, old_balance, bill_amount, total, received) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
        );
        ps.setInt(1, billNo);
        ps.setDate(2, new java.sql.Date(new java.util.Date().getTime()));
        ps.setString(3, toName);           
        ps.setDouble(4, amount); 
        ps.setDouble(5, closingBalance);
        ps.setDouble(6, bill_amount);
        ps.setDouble(7, total);          // before payment
        ps.setDouble(8, received);       // payment
        ps.executeUpdate();

        conn.close();

        JOptionPane.showMessageDialog(this,
            "Bill saved successfully! Closing Balance = " + closingBalance);
    }

    
    private void loadOldBalance(int billNo) {
    	try (Connection conn = DriverManager.getConnection(
    	        "jdbc:mysql://localhost:3306/vegetables", "root", "root")) {

            String sql = "SELECT old_balance AS total_balance FROM vegetables WHERE bill_no = ? ORDER BY id DESC limit 1;";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, billNo);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    double totalBalance = rs.getDouble("total_balance");
                    oldBalanceField.setText(String.valueOf(totalBalance));
                } else {
                    oldBalanceField.setText("0");
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            oldBalanceField.setText("0");
        }
    }
    
    

    private String getString(Object obj) {
        return obj != null ? obj.toString() : "";
    }

    private void exportPDF() throws Exception {
        String toName = toNameField.getText().trim();
        String userHome = System.getProperty("user.home");
        String downloadsPath = userHome + File.separator + "Downloads";
        String fileName = "Bill_" + toName.replaceAll("\\s+", "") + 
                          new SimpleDateFormat("yyyyMMdd").format(new Date()) + ".pdf";
        String filePath = downloadsPath + File.separator + fileName;

        Document document = new Document(PageSize.A4, 20, 20, 20, 20);
        PdfWriter.getInstance(document, new FileOutputStream(filePath));
        document.open();

        PdfPTable borderTable = new PdfPTable(1);
        borderTable.setWidthPercentage(100);

        PdfPTable contentTable = new PdfPTable(1);
        contentTable.setWidthPercentage(100);

        // Bill Table
        PdfPTable billTable = new PdfPTable(5);
        billTable.setWidthPercentage(100);
        billTable.setWidths(new float[]{1f, 4f, 2f, 2f, 2f});

        com.itextpdf.text.Font redFont = new com.itextpdf.text.Font(
                com.itextpdf.text.Font.FontFamily.HELVETICA, 14, 
                com.itextpdf.text.Font.BOLD, BaseColor.RED);

        Paragraph header = new Paragraph("SANDEEP VEGETABLE VENDOR\nWholesale Vegetable Market, BELGAUM.", redFont);
        header.setAlignment(Element.ALIGN_CENTER);

        // Info Table
        PdfPTable infoTable = new PdfPTable(3);
        infoTable.setWidthPercentage(100);
        infoTable.setWidths(new float[]{1f, 1f, 1f});
        infoTable.addCell(getCell("Prop.: Sandeep Bhosale", PdfPCell.ALIGN_LEFT));
        infoTable.addCell(getCell("Mob.: 8792116036 / 9916103676", PdfPCell.ALIGN_CENTER));
        infoTable.addCell(getCell("Date: " + dateField.getText(), PdfPCell.ALIGN_RIGHT));

        // To Table
        PdfPTable toTable = new PdfPTable(2);
        toTable.setWidthPercentage(100);
        toTable.setWidths(new float[]{1f, 1f});
        String selectedBillNo = (String) billNoField.getSelectedItem();
        if (selectedBillNo == null || selectedBillNo.equals("No Select")) {
            selectedBillNo = "0"; // or "" if you prefer blank
        }

        toTable.addCell(getCell("No: " + selectedBillNo, PdfPCell.ALIGN_LEFT));


        PdfPCell toCell = new PdfPCell();
        toCell.setBorder(PdfPCell.NO_BORDER);
        Paragraph toPara = new Paragraph("To: " + toName, 
            new com.itextpdf.text.Font(com.itextpdf.text.Font.FontFamily.HELVETICA, 12, 
                                       com.itextpdf.text.Font.NORMAL, BaseColor.RED));
        toPara.setAlignment(Element.ALIGN_RIGHT);
        toCell.addElement(toPara);
        toTable.addCell(toCell);

        // Bill Table Headers
        String[] headers = {"S. No.", "Particular", "Qty", "Rate", "Amount"};
        for (String title : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(title));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setBorder(PdfPCell.TOP | PdfPCell.BOTTOM);
            cell.setBorder(Rectangle.BOX);
            billTable.addCell(cell);
        }

        // Bill Rows
        double amountTotal = 0;
        int serial = 1;
        for (int i = 0; i < model.getRowCount(); i++) {
            billTable.addCell(String.valueOf(serial++));
            billTable.addCell(getString(model.getValueAt(i, 2)));
            billTable.addCell(getString(model.getValueAt(i, 3)));
            billTable.addCell(getString(model.getValueAt(i, 4)));
            String amtStr = getString(model.getValueAt(i, 5));
            billTable.addCell(amtStr);
            try {
                amountTotal += Double.parseDouble(amtStr);
            } catch (Exception ignored) {}
        }

        // Fill empty rows up to 30
        int rowsToFill = 30 - model.getRowCount() - 1;
        for (int i = 0; i < rowsToFill; i++) {
            for (int j = 0; j < 5; j++) {
                billTable.addCell(" ");
            }
        }

        // Amount row
        billTable.addCell(" ");
        billTable.addCell(" ");
        billTable.addCell(" ");
        billTable.addCell("Amount");
        billTable.addCell(String.format("%.2f", amountTotal));

        // Summary Table
        double other = parseDouble(otherField.getText());
        double hamali = parseDouble(hamaliField.getText());
        double bardan = parseDouble(bardanField.getText());
        double billAmount = parseDouble(billAmountField.getText());
        double oldBalance = parseDouble(oldBalanceField.getText());
        double totalFinal = parseDouble(totalField.getText());

        PdfPTable summaryTable = new PdfPTable(4);
        summaryTable.setWidthPercentage(100);
        summaryTable.setWidths(new float[]{2f, 2f, 2f, 2f});

        summaryTable.addCell(getBoxedCell("Bill Amount:", PdfPCell.ALIGN_LEFT, true, true));
        summaryTable.addCell(getBoxedCell(String.format("%.2f", billAmount), PdfPCell.ALIGN_LEFT, true, true));

        summaryTable.addCell(getBoxedCell("Other:", PdfPCell.ALIGN_LEFT, true, true));
        summaryTable.addCell(getBoxedCell(String.format("%.2f", other), PdfPCell.ALIGN_LEFT, true, true));

        summaryTable.addCell(getBoxedCell("Old Balance:", PdfPCell.ALIGN_LEFT, true, true));
        summaryTable.addCell(getBoxedCell(String.format("%.2f", oldBalance), PdfPCell.ALIGN_LEFT, true, true));

        summaryTable.addCell(getBoxedCell("Hamali:", PdfPCell.ALIGN_LEFT, true, true));
        summaryTable.addCell(getBoxedCell(String.format("%.2f", hamali), PdfPCell.ALIGN_LEFT, true, true));


        // ✅ Add Received only if user enabled it
        if (receivedField.isVisible() && !receivedField.getText().trim().isEmpty()) {
            summaryTable.addCell(getBoxedCell("Received:", PdfPCell.ALIGN_LEFT, true, false));
            summaryTable.addCell(getBoxedCell(receivedField.getText(), PdfPCell.ALIGN_LEFT, true, false));
            // Fill remaining two cells to keep table even
            summaryTable.addCell(getBoxedCell("", PdfPCell.ALIGN_LEFT, true, false));
            summaryTable.addCell(getBoxedCell("", PdfPCell.ALIGN_LEFT, true, false));
        }
        

        summaryTable.addCell(getBoxedCell("TOTAL:", PdfPCell.ALIGN_LEFT, true, false));
        summaryTable.addCell(getBoxedCell(String.format("%.2f", totalFinal), PdfPCell.ALIGN_LEFT, true, false));

        summaryTable.addCell(getBoxedCell("Bardan:", PdfPCell.ALIGN_LEFT, true, false));
        summaryTable.addCell(getBoxedCell(String.format("%.2f", bardan), PdfPCell.ALIGN_LEFT, true, false));
        


        // Container
        PdfPCell container = new PdfPCell();
        container.setPadding(10);
        container.setBorder(PdfPCell.NO_BORDER);
        container.addElement(header);
        container.addElement(infoTable);
        container.addElement(toTable);
        container.addElement(billTable);
        container.addElement(summaryTable);

        contentTable.addCell(container);

        PdfPCell borderCell = new PdfPCell(contentTable);
        borderCell.setBorder(PdfPCell.BOX | PdfPCell.BOTTOM); 
        borderCell.setPadding(5);
        borderTable.addCell(borderCell);

        document.add(borderTable);
        document.close();
        
        
     // ----- Convert PDF to Image -----
        File pdfFile = new File(filePath);
        PDDocument pdfDoc = PDDocument.load(pdfFile);
        PDFRenderer renderer = new PDFRenderer(pdfDoc);

        // Render first page at 300 DPI (high quality)
        BufferedImage image = renderer.renderImageWithDPI(0, 300);

        // Save as PNG (same name as PDF but with .png)
        String imageFilePath = filePath.replace(".pdf", ".png");
        ImageIO.write(image, "png", new File(imageFilePath));

        pdfDoc.close();

        
    }
    

    
    private PdfPCell getCell(String text, int alignment) {
	    PdfPCell cell = new PdfPCell(new Phrase(text));
	    cell.setPadding(5);
	    cell.setHorizontalAlignment(alignment);
	    cell.setBorder(PdfPCell.NO_BORDER);
	    return cell;
	}

	private PdfPCell getBoxedCell(String text, int alignment, boolean topBorder, boolean bottomBorder) {
	    PdfPCell cell = new PdfPCell(new Phrase(text));
	    cell.setPadding(5);
	    cell.setHorizontalAlignment(alignment);
	    cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
	    int border = 0;
	    if (topBorder) border |= PdfPCell.TOP;
	    if (bottomBorder) border |= PdfPCell.BOTTOM;
	    border |= PdfPCell.LEFT | PdfPCell.RIGHT;
	    cell.setBorder(border);
	    return cell;
	}

	private double safeparseDouble(String str) {
	    try {
	        return Double.parseDouble(str);
	    } catch (Exception e) {
	        return 0;
	    }
	}

	private String safegetString(Object obj) {
	    return obj != null ? obj.toString() : "";
	}
	
	// 🔹 Custom renderer
    class ToggleButtonRenderer extends JToggleButton implements TableCellRenderer {
        public ToggleButtonRenderer() {
            setOpaque(true);
        }
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            String text = (value == null) ? "kg" : value.toString();
            setText(text);
            setSelected("per piece".equalsIgnoreCase(text));
            return this;
        }
    }

    // 🔹 Custom editor
    class ToggleButtonEditor extends DefaultCellEditor {
        private final JToggleButton toggleButton;

        public ToggleButtonEditor() {
            super(new JCheckBox()); // dummy
            toggleButton = new JToggleButton("kg");
            toggleButton.addActionListener(e -> {
                if (toggleButton.isSelected()) {
                    toggleButton.setText("per piece");
                } else {
                    toggleButton.setText("kg");
                }
                fireEditingStopped();
            });
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value,
                                                     boolean isSelected, int row, int column) {
            String text = (value == null) ? "kg" : value.toString();
            toggleButton.setText(text);
            toggleButton.setSelected("per piece".equalsIgnoreCase(text));
            return toggleButton;
        }

        @Override
        public Object getCellEditorValue() {
            return toggleButton.getText();
        }
    }


    public static void main(String[] args) {
        SwingUtilities.invokeLater(VegetableBillApp::new);
    }
}

package com.filesystem.gui;

import com.filesystem.core.FSNodeInfo;
import com.filesystem.core.FileSystem;
import com.filesystem.core.FileSystemException;
import com.filesystem.local.LocalFileSystem;
import com.filesystem.vfs.VirtualFileSystem;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Set;

public class FileManagerGUI extends JFrame {
    private static final Set<String> DOCUMENT_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp",
            "rtf", "pages", "numbers", "key", "epub", "mobi"
    );

    private static final Set<String> MEDIA_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "bmp", "webp", "ico", "svg", "tiff", "tif",
            "mp3", "wav", "ogg", "flac", "aac", "m4a",
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm",
            "zip", "rar", "7z", "tar", "gz"
    );

    private static final Set<String> CODE_TEXT_EXTENSIONS = Set.of(
            "txt", "java", "py", "c", "cpp", "h", "hpp", "cs", "js", "jsx", "ts", "tsx",
            "html", "htm", "css", "scss", "sass", "json", "xml", "yaml", "yml", "md",
            "markdown", "sql", "sh", "bash", "properties", "ini",
            "cfg", "conf", "log", "csv", "tsv", "gradle", "kt", "kts", "go", "rs",
            "rb", "php", "dart", "swift", "lua", "r", "tex", "env", "gitignore"
    );

    private FileSystem fileSystem;
    private final FileTableModel tableModel = new FileTableModel();

    private final JTextField addressField = new JTextField();
    private final JTextField searchField = new JTextField(15);
    private final JTable fileTable = new JTable(tableModel);
    private final JTree dirTree = new JTree();
    private final JLabel statusLabel = new JLabel(" Ready");
    private final JComboBox<String> modeComboBox = new JComboBox<>(new String[]{"AFPFS Virtual Storage (VFS)", "AFPFS Local Storage (Host OS)"});

    public FileManagerGUI() {
        this(new VirtualFileSystem(true));
    }

    public FileManagerGUI(FileSystem initialFileSystem) {
        super("AFPFS - Advanced File Processing File System");
        this.fileSystem = initialFileSystem;
        setupUI();
        setupDragAndDrop();
        refreshAll();
    }

    private void setupUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1080, 700);
        setLocationRelativeTo(null);

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        JPanel topPanel = new JPanel(new BorderLayout(5, 5));
        topPanel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);

        JButton upBtn = new JButton("Up");
        upBtn.setToolTipText("Go to parent directory");
        upBtn.addActionListener(e -> navigateUp());

        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.setToolTipText("Refresh directory contents");
        refreshBtn.addActionListener(e -> refreshAll());

        JButton uploadBtn = new JButton("Upload File");
        uploadBtn.setToolTipText("Upload/import a file from your computer into this folder");
        uploadBtn.addActionListener(e -> handleUpload());

        JButton exportBtn = new JButton("Export File");
        exportBtn.setToolTipText("Export/download selected file to your computer");
        exportBtn.addActionListener(e -> handleExport());

        JButton openBtn = new JButton("Open / View");
        openBtn.setToolTipText("Open file normally (Word in Word, PDF in PDF viewer, Code in Editor)");
        openBtn.addActionListener(e -> handleOpenSelected());

        JButton newFolderBtn = new JButton("+ New Folder");
        newFolderBtn.addActionListener(e -> handleNewFolder());

        JButton newFileBtn = new JButton("+ New File");
        newFileBtn.addActionListener(e -> handleNewFile());

        JButton renameBtn = new JButton("Rename");
        renameBtn.addActionListener(e -> handleRename());

        JButton deleteBtn = new JButton("Delete");
        deleteBtn.addActionListener(e -> handleDelete());

        toolBar.add(upBtn);
        toolBar.add(refreshBtn);
        toolBar.addSeparator();
        toolBar.add(uploadBtn);
        toolBar.add(exportBtn);
        toolBar.add(openBtn);
        toolBar.addSeparator();
        toolBar.add(newFolderBtn);
        toolBar.add(newFileBtn);
        toolBar.add(renameBtn);
        toolBar.add(deleteBtn);

        JPanel navPanel = new JPanel(new BorderLayout(6, 0));
        JPanel leftNav = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        leftNav.add(new JLabel("Mode:"));
        leftNav.add(modeComboBox);
        modeComboBox.addActionListener(e -> handleModeChange());

        JPanel centerNav = new JPanel(new BorderLayout(5, 0));
        centerNav.add(new JLabel("Path: "), BorderLayout.WEST);
        centerNav.add(addressField, BorderLayout.CENTER);
        JButton goBtn = new JButton("Go");
        goBtn.addActionListener(e -> navigateTo(addressField.getText().trim()));
        addressField.addActionListener(e -> navigateTo(addressField.getText().trim()));
        centerNav.add(goBtn, BorderLayout.EAST);

        JPanel rightNav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        rightNav.add(new JLabel("Search:"));
        rightNav.add(searchField);
        JButton searchBtn = new JButton("Find");
        searchBtn.addActionListener(e -> handleSearch());
        searchField.addActionListener(e -> handleSearch());
        rightNav.add(searchBtn);

        navPanel.add(leftNav, BorderLayout.WEST);
        navPanel.add(centerNav, BorderLayout.CENTER);
        navPanel.add(rightNav, BorderLayout.EAST);

        topPanel.add(toolBar, BorderLayout.NORTH);
        topPanel.add(navPanel, BorderLayout.SOUTH);
        add(topPanel, BorderLayout.NORTH);

        fileTable.setRowHeight(26);
        fileTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        fileTable.getColumnModel().getColumn(0).setPreferredWidth(280);
        fileTable.getColumnModel().getColumn(1).setPreferredWidth(80);
        fileTable.getColumnModel().getColumn(2).setPreferredWidth(100);
        fileTable.getColumnModel().getColumn(3).setPreferredWidth(160);
        fileTable.getColumnModel().getColumn(4).setPreferredWidth(100);

        fileTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) {
                    int row = fileTable.rowAtPoint(e.getPoint());
                    if (row >= 0 && !fileTable.isRowSelected(row)) {
                        fileTable.setRowSelectionInterval(row, row);
                    }
                } else if (e.getClickCount() == 2) {
                    handleOpenSelected();
                }
            }
        });

        JPopupMenu contextMenu = new JPopupMenu();
        JMenuItem ctxOpen = new JMenuItem("Open (Default System App)");
        ctxOpen.addActionListener(e -> handleOpenSystemApp());
        JMenuItem ctxEdit = new JMenuItem("Open in Code/Text Editor");
        ctxEdit.addActionListener(e -> handleOpenCodeEditor());
        JMenuItem ctxUpload = new JMenuItem("Upload File...");
        ctxUpload.addActionListener(e -> handleUpload());
        JMenuItem ctxExport = new JMenuItem("Export Selected File...");
        ctxExport.addActionListener(e -> handleExport());
        JMenuItem ctxNewFolder = new JMenuItem("New Folder...");
        ctxNewFolder.addActionListener(e -> handleNewFolder());
        JMenuItem ctxNewFile = new JMenuItem("New File...");
        ctxNewFile.addActionListener(e -> handleNewFile());
        JMenuItem ctxRename = new JMenuItem("Rename...");
        ctxRename.addActionListener(e -> handleRename());
        JMenuItem ctxDelete = new JMenuItem("Delete");
        ctxDelete.addActionListener(e -> handleDelete());
        JMenuItem ctxRefresh = new JMenuItem("Refresh");
        ctxRefresh.addActionListener(e -> refreshAll());

        contextMenu.add(ctxOpen);
        contextMenu.add(ctxEdit);
        contextMenu.addSeparator();
        contextMenu.add(ctxUpload);
        contextMenu.add(ctxExport);
        contextMenu.addSeparator();
        contextMenu.add(ctxNewFolder);
        contextMenu.add(ctxNewFile);
        contextMenu.add(ctxRename);
        contextMenu.add(ctxDelete);
        contextMenu.addSeparator();
        contextMenu.add(ctxRefresh);

        fileTable.setComponentPopupMenu(contextMenu);

        JScrollPane tableScroll = new JScrollPane(fileTable);
        JScrollPane treeScroll = new JScrollPane(dirTree);
        treeScroll.setPreferredSize(new Dimension(240, 400));

        dirTree.addTreeSelectionListener(e -> {
            DefaultMutableTreeNode selected = (DefaultMutableTreeNode) dirTree.getLastSelectedPathComponent();
            if (selected != null && selected.getUserObject() instanceof String nodePath) {
                if (!nodePath.equals(fileSystem.getCurrentDirectory())) {
                    navigateTo(nodePath);
                }
            }
        });

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, treeScroll, tableScroll);
        splitPane.setDividerLocation(250);
        add(splitPane, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));
        bottomPanel.add(statusLabel, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void setupDragAndDrop() {
        DropTarget dropTarget = new DropTarget(fileTable, new DropTargetAdapter() {
            @Override
            public void drop(DropTargetDropEvent dtde) {
                try {
                    dtde.acceptDrop(DnDConstants.ACTION_COPY);
                    Object data = dtde.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    if (data instanceof List<?> list) {
                        int imported = 0;
                        for (Object o : list) {
                            if (o instanceof File f && f.isFile()) {
                                byte[] bytes = Files.readAllBytes(f.toPath());
                                String cur = fileSystem.getCurrentDirectory();
                                String targetPath = (cur.endsWith("/"))
                                        ? (cur + f.getName())
                                        : (cur + "/" + f.getName());
                                fileSystem.writeBytes(targetPath, bytes);
                                imported++;
                            }
                        }
                        refreshAll();
                        if (imported > 0) {
                            JOptionPane.showMessageDialog(FileManagerGUI.this,
                                    "Successfully uploaded " + imported + " file(s) via Drag & Drop!",
                                    "Upload Complete", JOptionPane.INFORMATION_MESSAGE);
                        }
                    }
                } catch (Exception ex) {
                    showError("Failed to drop files: " + ex.getMessage());
                }
            }
        });
        fileTable.setDropTarget(dropTarget);
    }

    private void handleModeChange() {
        int selected = modeComboBox.getSelectedIndex();
        if (selected == 0) {
            fileSystem = new VirtualFileSystem(true);
        } else {
            fileSystem = new LocalFileSystem();
        }
        refreshAll();
    }

    private void refreshAll() {
        addressField.setText(fileSystem.getCurrentDirectory());
        refreshTable();
        refreshTree();
    }

    private void refreshTable() {
        try {
            List<FSNodeInfo> items = fileSystem.listDirectory(null, true);
            tableModel.setItems(items);

            long totalBytes = 0;
            int fileCount = 0;
            int dirCount = 0;
            for (FSNodeInfo item : items) {
                if (item.isDirectory()) {
                    dirCount++;
                } else {
                    fileCount++;
                    totalBytes += item.getSize();
                }
            }

            statusLabel.setText(String.format(" %s | %d Folders, %d Files | Total Size: %s",
                    fileSystem.getFileSystemType(),
                    dirCount,
                    fileCount,
                    formatBytes(totalBytes)));
        } catch (FileSystemException e) {
            showError("Failed to list directory: " + e.getMessage());
        }
    }

    private void refreshTree() {
        DefaultMutableTreeNode rootNode = new DefaultMutableTreeNode(fileSystem.getCurrentDirectory());
        try {
            List<FSNodeInfo> items = fileSystem.listDirectory(null, false);
            for (FSNodeInfo item : items) {
                if (item.isDirectory()) {
                    DefaultMutableTreeNode subNode = new DefaultMutableTreeNode(item.getPath());
                    rootNode.add(subNode);
                }
            }
        } catch (Exception ignored) {
        }
        dirTree.setModel(new DefaultTreeModel(rootNode));
    }

    private void navigateTo(String path) {
        try {
            fileSystem.changeDirectory(path);
            refreshAll();
        } catch (FileSystemException e) {
            showError("Cannot open directory: " + e.getMessage());
        }
    }

    private void navigateUp() {
        navigateTo("..");
    }

    private void handleOpenSelected() {
        int row = fileTable.getSelectedRow();
        if (row < 0) {
            showError("Please select a file to open.");
            return;
        }
        FSNodeInfo item = tableModel.getItem(row);
        if (item == null) return;

        if (item.isDirectory()) {
            navigateTo(item.getPath());
        } else {
            openFileNormally(item.getPath());
        }
    }

    private void handleOpenSystemApp() {
        int row = fileTable.getSelectedRow();
        if (row < 0) {
            showError("Please select a file to open.");
            return;
        }
        FSNodeInfo item = tableModel.getItem(row);
        if (item.isDirectory()) {
            showError("Selected item is a directory.");
            return;
        }
        openWithSystemDefaultApp(item.getPath());
    }

    private void handleOpenCodeEditor() {
        int row = fileTable.getSelectedRow();
        if (row < 0) {
            showError("Please select a file to open.");
            return;
        }
        FSNodeInfo item = tableModel.getItem(row);
        if (item.isDirectory()) {
            showError("Selected item is a directory.");
            return;
        }
        openCodeEditor(item.getPath());
    }

    private void openFileNormally(String filePath) {
        String ext = getFileExtension(filePath).toLowerCase();

        if (DOCUMENT_EXTENSIONS.contains(ext) || MEDIA_EXTENSIONS.contains(ext)) {
            openWithSystemDefaultApp(filePath);
            return;
        }

        if (CODE_TEXT_EXTENSIONS.contains(ext)) {
            openCodeEditor(filePath);
            return;
        }

        try {
            byte[] data = fileSystem.readBytes(filePath);
            if (isBinaryData(data)) {
                openWithSystemDefaultApp(filePath);
            } else {
                openCodeEditor(filePath);
            }
        } catch (Exception e) {
            openWithSystemDefaultApp(filePath);
        }
    }

    private void openWithSystemDefaultApp(String filePath) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            showError("System default desktop opening is not supported in this environment.");
            return;
        }

        try {
            File fileToOpen;
            String fileName = getFileName(filePath);

            if (fileSystem instanceof LocalFileSystem) {
                fileToOpen = new File(fileSystem.resolvePath(filePath));
            } else {
                byte[] data = fileSystem.readBytes(filePath);
                Path tempDir = Paths.get(System.getProperty("java.io.tmpdir"), "afpfs_open");
                if (!Files.exists(tempDir)) {
                    Files.createDirectories(tempDir);
                }
                Path tempFile = tempDir.resolve(fileName);
                Files.write(tempFile, data, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                fileToOpen = tempFile.toFile();
                fileToOpen.deleteOnExit();
            }

            if (!fileToOpen.exists()) {
                showError("File does not exist: " + fileToOpen.getAbsolutePath());
                return;
            }

            Desktop.getDesktop().open(fileToOpen);
            statusLabel.setText(" Opened '" + fileName + "' in default system application.");
        } catch (Exception ex) {
            int opt = JOptionPane.showConfirmDialog(this,
                    "Could not launch external application for this file: " + ex.getMessage() +
                    "\n\nWould you like to open it in the Code/Text editor anyway?",
                    "Open File",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE);
            if (opt == JOptionPane.YES_OPTION) {
                openCodeEditor(filePath);
            }
        }
    }

    private void openCodeEditor(String filePath) {
        try {
            byte[] data = fileSystem.readBytes(filePath);
            String content = new String(data, StandardCharsets.UTF_8);
            String fileName = getFileName(filePath);

            JDialog dialog = new JDialog(this, "AFPFS Editor - " + fileName, true);
            dialog.setSize(850, 620);
            dialog.setLocationRelativeTo(this);
            dialog.setLayout(new BorderLayout(5, 5));

            JPanel headerPanel = new JPanel(new BorderLayout());
            headerPanel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Color.LIGHT_GRAY),
                    BorderFactory.createEmptyBorder(6, 12, 6, 12)
            ));
            headerPanel.setBackground(new Color(245, 248, 250));
            JLabel pathLabel = new JLabel("File: " + filePath + "  |  Size: " + formatBytes(data.length));
            pathLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            headerPanel.add(pathLabel, BorderLayout.WEST);

            JTextArea textArea = new JTextArea(content);
            textArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
            textArea.setTabSize(4);
            textArea.setCaretPosition(0);

            JTextArea lines = new JTextArea(" 1 \n");
            lines.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
            lines.setBackground(new Color(238, 240, 242));
            lines.setForeground(new Color(130, 130, 130));
            lines.setEditable(false);
            lines.setFocusable(false);
            lines.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 6));

            Runnable updateLines = () -> {
                int lineCount = textArea.getLineCount();
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i <= lineCount; i++) {
                    sb.append(String.format("%3d \n", i));
                }
                lines.setText(sb.toString());
            };
            updateLines.run();

            textArea.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { updateLines.run(); }
                @Override public void removeUpdate(DocumentEvent e) { updateLines.run(); }
                @Override public void changedUpdate(DocumentEvent e) { updateLines.run(); }
            });

            JScrollPane scrollPane = new JScrollPane(textArea);
            scrollPane.setRowHeaderView(lines);

            JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
            bottomPanel.setBorder(BorderFactory.createEmptyBorder(6, 12, 8, 12));

            JLabel infoStatus = new JLabel("UTF-8 Encoding  |  Editing Mode");
            infoStatus.setForeground(Color.DARK_GRAY);
            bottomPanel.add(infoStatus, BorderLayout.WEST);

            JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            JButton saveBtn = new JButton("Save Changes");
            saveBtn.addActionListener(e -> {
                try {
                    fileSystem.writeFile(filePath, textArea.getText(), false);
                    refreshTable();
                    JOptionPane.showMessageDialog(dialog, "File saved successfully!", "Saved", JOptionPane.INFORMATION_MESSAGE);
                } catch (FileSystemException ex) {
                    showError("Save failed: " + ex.getMessage());
                }
            });

            JButton extBtn = new JButton("Open in Notepad / System App");
            extBtn.addActionListener(e -> openWithSystemDefaultApp(filePath));

            JButton closeBtn = new JButton("Close");
            closeBtn.addActionListener(e -> dialog.dispose());

            btnPanel.add(saveBtn);
            btnPanel.add(extBtn);
            btnPanel.add(closeBtn);

            bottomPanel.add(btnPanel, BorderLayout.EAST);

            dialog.add(headerPanel, BorderLayout.NORTH);
            dialog.add(scrollPane, BorderLayout.CENTER);
            dialog.add(bottomPanel, BorderLayout.SOUTH);

            dialog.setVisible(true);
        } catch (Exception ex) {
            showError("Could not open file in editor: " + ex.getMessage());
        }
    }

    private void handleUpload() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select File(s) to Upload / Import");
        chooser.setMultiSelectionEnabled(true);
        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File[] files = chooser.getSelectedFiles();
            int count = 0;
            for (File file : files) {
                try {
                    byte[] data = Files.readAllBytes(file.toPath());
                    String cur = fileSystem.getCurrentDirectory();
                    String targetPath = (cur.endsWith("/"))
                            ? (cur + file.getName())
                            : (cur + "/" + file.getName());
                    fileSystem.writeBytes(targetPath, data);
                    count++;
                } catch (Exception ex) {
                    showError("Failed to upload " + file.getName() + ": " + ex.getMessage());
                }
            }
            refreshAll();
            if (count > 0) {
                JOptionPane.showMessageDialog(this,
                        "Successfully uploaded " + count + " file(s) into:\n" + fileSystem.getCurrentDirectory(),
                        "Upload Complete", JOptionPane.INFORMATION_MESSAGE);
            }
        }
    }

    private void handleExport() {
        int row = fileTable.getSelectedRow();
        if (row < 0) {
            showError("Please select a file to export/download.");
            return;
        }
        FSNodeInfo item = tableModel.getItem(row);
        if (item.isDirectory()) {
            showError("Please select a file to export, not a folder.");
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(item.getName()));
        chooser.setDialogTitle("Save / Export File As");
        int result = chooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File dest = chooser.getSelectedFile();
            try {
                byte[] data = fileSystem.readBytes(item.getPath());
                Files.write(dest.toPath(), data);
                JOptionPane.showMessageDialog(this,
                        "File successfully exported to:\n" + dest.getAbsolutePath(),
                        "Export Complete", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                showError("Failed to export file: " + ex.getMessage());
            }
        }
    }

    private void handleNewFolder() {
        String name = JOptionPane.showInputDialog(this, "Enter folder name:", "New Folder", JOptionPane.QUESTION_MESSAGE);
        if (name != null && !name.trim().isEmpty()) {
            try {
                fileSystem.makeDirectory(name.trim(), false);
                refreshAll();
            } catch (FileSystemException e) {
                showError("Could not create folder: " + e.getMessage());
            }
        }
    }

    private void handleNewFile() {
        String name = JOptionPane.showInputDialog(this, "Enter file name:", "New File", JOptionPane.QUESTION_MESSAGE);
        if (name != null && !name.trim().isEmpty()) {
            try {
                fileSystem.createFile(name.trim());
                refreshAll();
            } catch (FileSystemException e) {
                showError("Could not create file: " + e.getMessage());
            }
        }
    }

    private void handleRename() {
        int row = fileTable.getSelectedRow();
        if (row < 0) {
            showError("Please select an item to rename.");
            return;
        }
        FSNodeInfo item = tableModel.getItem(row);
        String newName = JOptionPane.showInputDialog(this, "Enter new name:", item.getName());
        if (newName != null && !newName.trim().isEmpty() && !newName.trim().equals(item.getName())) {
            try {
                fileSystem.move(item.getPath(), newName.trim());
                refreshAll();
            } catch (FileSystemException e) {
                showError("Rename failed: " + e.getMessage());
            }
        }
    }

    private void handleDelete() {
        int row = fileTable.getSelectedRow();
        if (row < 0) {
            showError("Please select an item to delete.");
            return;
        }
        FSNodeInfo item = tableModel.getItem(row);
        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to delete '" + item.getName() + "'?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            try {
                fileSystem.delete(item.getPath(), true);
                refreshAll();
            } catch (FileSystemException e) {
                showError("Delete failed: " + e.getMessage());
            }
        }
    }

    private void handleSearch() {
        String query = searchField.getText().trim();
        if (query.isEmpty()) {
            refreshTable();
            return;
        }
        try {
            List<FSNodeInfo> matches = fileSystem.search(query, null);
            tableModel.setItems(matches);
            statusLabel.setText(" Found " + matches.size() + " match(es) for '" + query + "'");
        } catch (FileSystemException e) {
            showError("Search failed: " + e.getMessage());
        }
    }

    private String getFileName(String path) {
        if (path == null || path.isEmpty()) return "file";
        int idx = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return idx >= 0 ? path.substring(idx + 1) : path;
    }

    private String getFileExtension(String path) {
        String name = getFileName(path);
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1) : "";
    }

    private boolean isBinaryData(byte[] data) {
        if (data == null) return false;
        int limit = Math.min(data.length, 1024);
        for (int i = 0; i < limit; i++) {
            if (data[i] == 0) {
                return true;
            }
        }
        return false;
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "AFPFS Error", JOptionPane.ERROR_MESSAGE);
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        char unit = "KMGTPE".charAt(exp - 1);
        return String.format("%.1f %sB", bytes / Math.pow(1024, exp), unit);
    }

    public static void launch(FileSystem fs) {
        SwingUtilities.invokeLater(() -> {
            FileManagerGUI gui = new FileManagerGUI(fs);
            gui.setVisible(true);
        });
    }
}

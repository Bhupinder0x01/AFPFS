package com.filesystem.gui;

import com.filesystem.core.FSNodeInfo;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

public class FileTableModel extends AbstractTableModel {
    private static final String[] COLUMNS = {"Name", "Type", "Size", "Last Modified", "Permissions"};
    private final List<FSNodeInfo> items = new ArrayList<>();

    public void setItems(List<FSNodeInfo> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        fireTableDataChanged();
    }

    public FSNodeInfo getItem(int rowIndex) {
        if (rowIndex >= 0 && rowIndex < items.size()) {
            return items.get(rowIndex);
        }
        return null;
    }

    @Override
    public int getRowCount() {
        return items.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        FSNodeInfo item = items.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> (item.isDirectory() ? "📁 " : "📄 ") + item.getName();
            case 1 -> item.isDirectory() ? "Folder" : "File";
            case 2 -> item.getFormattedSize();
            case 3 -> item.getFormattedModifiedTime();
            case 4 -> item.getPermissionsString();
            default -> "";
        };
    }
}

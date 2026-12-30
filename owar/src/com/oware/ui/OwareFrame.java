package com.oware.ui;

import com.oware.logic.GameRuleSet;
import com.oware.logic.GameService;
import com.oware.logic.RelaxedOwareRules;
import com.oware.logic.StandardOwareRules;
import com.oware.model.*;
import com.oware.model.GameExceptions.InvalidMoveException;
import com.oware.model.GameExceptions.PersistenceException;
import com.oware.persistence.GameRepository;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class OwareFrame extends JFrame {
    private static final Path DEFAULT_SAVE = Paths.get(System.getProperty("user.home"), "oware_save.txt");

    private final GameService service;
    private final GameRepository repository;
    private final BoardPanel boardPanel;
    private final JLabel statusLabel;
    private final DefaultTableModel historyModel;
    private final JTable historyTable;

    private final JButton newBtn;
    private final JButton undoBtn;
    private final JButton saveBtn;
    private final JButton loadBtn;
    private final JButton deleteSaveBtn;

    private final JTextField southNameField;
    private final JTextField northNameField;
    private final JComboBox<String> ruleSetBox;
    private final JTabbedPane tabs;

    private Path lastUsedFile = DEFAULT_SAVE;
    private boolean ioInProgress = false;

    public OwareFrame() {
        super("CS2001 Owari Game (2 Players)");
        this.service = new GameService();
        this.repository = new GameRepository();

        service.startNewGame(
                new Player("P1", "Player 1", 0),
                new Player("P2", "Player 2", 1),
                new StandardOwareRules()
        );

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (!ioInProgress) {
                    runAfterConfirmingUnsaved(OwareFrame.this::dispose);
                }
            }
        });

        setLayout(new BorderLayout(8, 8));

        // Top toolbar
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        newBtn = new JButton("New Game");
        undoBtn = new JButton("Undo Last Move");
        saveBtn = new JButton("Save Game");
        loadBtn = new JButton("Load Game");
        deleteSaveBtn = new JButton("Delete Save");
        toolbar.add(newBtn);
        toolbar.add(undoBtn);
        toolbar.add(saveBtn);
        toolbar.add(loadBtn);
        toolbar.add(deleteSaveBtn);
        add(toolbar, BorderLayout.NORTH);

        // Main tabbed pane
        tabs = new JTabbedPane();

        // Tab 1: Board
        boardPanel = new BoardPanel(service, this::handlePitClick);
        JPanel gameTab = new JPanel(new BorderLayout());
        gameTab.add(boardPanel, BorderLayout.CENTER);
        tabs.addTab("Game Board", gameTab);

        // Tab 2: Move History (sortable JTable + selection inspection)
        historyModel = new DefaultTableModel(
                new Object[]{"Turn", "Player", "Pit #", "Seeds Sown", "Captured"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int col) {
                return (col == 1) ? String.class : Integer.class;
            }
        };
        historyTable = new JTable(historyModel);
        historyTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        historyTable.setAutoCreateRowSorter(true);

        JButton inspectMoveBtn = new JButton("Inspect Selected Move");
        inspectMoveBtn.addActionListener(e -> inspectSelectedMove());
        JPanel historyActions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        historyActions.add(inspectMoveBtn);

        JPanel historyTab = new JPanel(new BorderLayout(6, 6));
        historyTab.add(new JScrollPane(historyTable), BorderLayout.CENTER);
        historyTab.add(historyActions, BorderLayout.SOUTH);
        tabs.addTab("Move History", historyTab);

        // Tab 3: Setup / Rules (GridBagLayout)
        JPanel settingsPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.anchor = GridBagConstraints.WEST;

        southNameField = new JTextField("Player 1", 18);
        northNameField = new JTextField("Player 2", 18);
        ruleSetBox = new JComboBox<>(new String[]{
                new StandardOwareRules().getDisplayName(),
                new RelaxedOwareRules().getDisplayName()
        });
        JButton applyNewGameBtn = new JButton("Start Configured Game");

        gbc.gridx = 0; gbc.gridy = 0; settingsPanel.add(new JLabel("South Player (P1):"), gbc);
        gbc.gridx = 1; settingsPanel.add(southNameField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; settingsPanel.add(new JLabel("North Player (P2):"), gbc);
        gbc.gridx = 1; settingsPanel.add(northNameField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; settingsPanel.add(new JLabel("Rule Set:"), gbc);
        gbc.gridx = 1; settingsPanel.add(ruleSetBox, gbc);
        gbc.gridx = 1; gbc.gridy = 3; settingsPanel.add(applyNewGameBtn, gbc);

        tabs.addTab("Setup / Rules", settingsPanel);
        add(tabs, BorderLayout.CENTER);

        // Status bar
        statusLabel = new JLabel(" ");
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));
        add(statusLabel, BorderLayout.SOUTH);

        // Button wiring
        newBtn.addActionListener(e -> runAfterConfirmingUnsaved(this::startConfiguredGame));
        applyNewGameBtn.addActionListener(e -> runAfterConfirmingUnsaved(() -> {
            if (startConfiguredGame()) {
                tabs.setSelectedIndex(0);
            }
        }));
        undoBtn.addActionListener(e -> handleUndo());
        saveBtn.addActionListener(e -> performSaveAsync(null));
        loadBtn.addActionListener(e -> runAfterConfirmingUnsaved(this::performLoadAsync));
        deleteSaveBtn.addActionListener(e -> handleDeleteSave());

        refreshViews();
        pack();
        setMinimumSize(new Dimension(780, 440));
        setLocationRelativeTo(null);
    }

    private GameRuleSet getSelectedRuleSet() {
        return (ruleSetBox.getSelectedIndex() == 1)
                ? new RelaxedOwareRules()
                : new StandardOwareRules();
    }

    private void selectRuleSetInBox(GameRuleSet rules) {
        if (RelaxedOwareRules.ID.equals(rules.getRuleId())) {
            ruleSetBox.setSelectedIndex(1);
        } else {
            ruleSetBox.setSelectedIndex(0);
        }
    }

    private boolean startConfiguredGame() {
        String p1 = southNameField.getText().trim();
        String p2 = northNameField.getText().trim();
        if (p1.isEmpty() || p2.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Player names cannot be empty.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        if (p1.equalsIgnoreCase(p2)) {
            JOptionPane.showMessageDialog(this, "Player names must be different.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        service.startNewGame(
                new Player("P1", p1, 0),
                new Player("P2", p2, 1),
                getSelectedRuleSet()
        );
        refreshViews();
        return true;
    }

    private void handlePitClick(int pitIndex) {
        if (ioInProgress) return;
        GameState state = service.getState();
        if (state == null || state.isGameOver()) {
            JOptionPane.showMessageDialog(this, "Game is over. Start a new game to play again.",
                    "Game Over", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        try {
            service.playMove(pitIndex);
            refreshViews();
        } catch (InvalidMoveException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Invalid Move", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void handleUndo() {
        GameState state = service.getState();
        if (state == null || state.getHistory().isEmpty()) {
            JOptionPane.showMessageDialog(this, "There are no moves to undo.",
                    "Nothing to Undo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Undo the last move?",
                "Confirm Undo",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            MoveRecord undone = service.undoLastMove();
            refreshViews();
            statusLabel.setText("Undid move #" + undone.getTurnNumber() + " (" + undone.getPlayerName() + ").");
        } catch (InvalidMoveException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Undo Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void inspectSelectedMove() {
        int viewRow = historyTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a move row from the table first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int modelRow = historyTable.convertRowIndexToModel(viewRow);
        List<MoveRecord> history = service.getState().getHistory();
        MoveRecord m = history.get(modelRow);

        String details = String.format(
                "Turn #%d%nPlayer: %s (ID: %s)%nPit: #%d%nSeeds Sown: %d%nSeeds Captured: %d",
                m.getTurnNumber(), m.getPlayerName(), m.getPlayerId(),
                m.getPitIndex() + 1, m.getSeedsSown(), m.getSeedsCaptured()
        );
        JOptionPane.showMessageDialog(this, details, "Move Details", JOptionPane.INFORMATION_MESSAGE);
    }

    private Path chooseSaveFile(String title, boolean isSave) {
        JFileChooser chooser = new JFileChooser(lastUsedFile.toAbsolutePath().getParent().toFile());
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("Owari Save Files (*.txt)", "txt"));
        chooser.setSelectedFile(lastUsedFile.toFile());

        int result = isSave ? chooser.showSaveDialog(this) : chooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        File selected = chooser.getSelectedFile();
        return selected.toPath();
    }

    private void performSaveAsync(Runnable onSuccess) {
        Path target = chooseSaveFile("Save Owari Game", true);
        if (target == null) {
            return;
        }
        GameState snapshot = service.getState();
        setIoBusy(true, "Saving game...");

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                repository.save(snapshot, target);
                return null;
            }

            @Override
            protected void done() {
                setIoBusy(false, null);
                try {
                    get();
                    lastUsedFile = target;
                    snapshot.setDirty(false);
                    refreshViews();
                    JOptionPane.showMessageDialog(OwareFrame.this,
                            "Game saved to:\n" + target, "Saved", JOptionPane.INFORMATION_MESSAGE);
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(OwareFrame.this,
                            cause.getMessage(), "Save Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void performLoadAsync() {
        Path source = chooseSaveFile("Load Owari Game", false);
        if (source == null) {
            return;
        }
        setIoBusy(true, "Loading game...");

        new SwingWorker<GameState, Void>() {
            @Override
            protected GameState doInBackground() throws Exception {
                return repository.load(source);
            }

            @Override
            protected void done() {
                setIoBusy(false, null);
                try {
                    GameState loaded = get();
                    service.setState(loaded);
                    lastUsedFile = source;
                    southNameField.setText(loaded.getPlayer(0).getName());
                    northNameField.setText(loaded.getPlayer(1).getName());
                    selectRuleSetInBox(loaded.getRules());
                    refreshViews();
                    JOptionPane.showMessageDialog(OwareFrame.this,
                            "Game loaded successfully.", "Loaded", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(OwareFrame.this,
                            cause.getMessage(), "Load Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void handleDeleteSave() {
        Path target = chooseSaveFile("Delete Saved Game", false);
        if (target == null) {
            return;
        }
        if (!Files.exists(target)) {
            JOptionPane.showMessageDialog(this, "Selected file does not exist:\n" + target,
                    "File Not Found", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Permanently delete this save file?\n" + target,
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            Files.delete(target);
            JOptionPane.showMessageDialog(this, "Save file deleted.", "Deleted", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Failed to delete file: " + ex.getMessage(),
                    "Delete Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void runAfterConfirmingUnsaved(Runnable action) {
        GameState state = service.getState();
        if (state == null || !state.isDirty()) {
            action.run();
            return;
        }
        int choice = JOptionPane.showConfirmDialog(
                this,
                "You have unsaved changes. Save before continuing?",
                "Unsaved Changes",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (choice == JOptionPane.CANCEL_OPTION || choice == JOptionPane.CLOSED_OPTION) {
            return;
        }
        if (choice == JOptionPane.NO_OPTION) {
            action.run();
            return;
        }
        performSaveAsync(action);
    }

    private void setIoBusy(boolean busy, String message) {
        ioInProgress = busy;
        newBtn.setEnabled(!busy);
        undoBtn.setEnabled(!busy);
        saveBtn.setEnabled(!busy);
        loadBtn.setEnabled(!busy);
        deleteSaveBtn.setEnabled(!busy);
        if (message != null) {
            statusLabel.setText(message);
        }
    }

    private void refreshViews() {
        boardPanel.repaint();
        historyModel.setRowCount(0);
        GameState state = service.getState();
        if (state == null) return;

        for (MoveRecord m : state.getHistory()) {
            historyModel.addRow(new Object[]{
                    m.getTurnNumber(), m.getPlayerName(), m.getPitIndex() + 1,
                    m.getSeedsSown(), m.getSeedsCaptured()
            });
        }

        String ruleLabel = state.getRules().getRuleId();
        if (state.isGameOver()) {
            int winner = state.getWinnerSide();
            String msg = (winner == -1)
                    ? "Game Over! Draw (" + state.getBoard().getStore(0) + " - " + state.getBoard().getStore(1) + ")"
                    : "Game Over! Winner: " + state.getPlayer(winner).getName()
                    + " (" + state.getBoard().getStore(0) + " - " + state.getBoard().getStore(1) + ")";
            statusLabel.setText(msg + "  |  Rules: " + ruleLabel);
        } else {
            statusLabel.setText("Turn: " + state.getCurrentPlayer().getName()
                    + "  |  Score: " + state.getBoard().getStore(0) + " - " + state.getBoard().getStore(1)
                    + "  |  Rules: " + ruleLabel
                    + (state.isDirty() ? "  (Unsaved)" : ""));
        }
    }
}

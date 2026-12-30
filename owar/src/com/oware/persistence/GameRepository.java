package com.oware.persistence;

import com.oware.logic.GameRuleSet;
import com.oware.logic.RelaxedOwareRules;
import com.oware.logic.StandardOwareRules;
import com.oware.model.*;
import com.oware.model.GameExceptions.PersistenceException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Structured UTF-8 text persistence format:
 *   OWARI_SAVE_V2
 *   RULESET=<STANDARD or RELAXED>
 *   P0=<escapedId>|<escapedName>
 *   P1=<escapedId>|<escapedName>
 *   TURN=<0 or 1>
 *   GAME_OVER=<true or false>
 *   WINNER=<-1, 0, or 1>
 *   PITS=<12 comma-separated non-negative ints>
 *   STORES=<s0,s1>
 *   MOVE=<turn>|<escapedPlayerId>|<escapedPlayerName>|<pitIndex>|<seedsSown>|<seedsCaptured>
 */
public class GameRepository {
    private static final String HEADER = "OWARI_SAVE_V2";

    public void save(GameState state, Path targetFile) throws PersistenceException {
        if (state == null || targetFile == null) {
            throw new PersistenceException("Game state and target file are required.");
        }

        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        lines.add("RULESET=" + state.getRules().getRuleId());
        lines.add("P0=" + formatPlayer(state.getPlayer(0)));
        lines.add("P1=" + formatPlayer(state.getPlayer(1)));
        lines.add("TURN=" + state.getCurrentSide());
        lines.add("GAME_OVER=" + state.isGameOver());
        lines.add("WINNER=" + state.getWinnerSide());

        int[] pits = state.getBoard().getPitsSnapshot();
        StringBuilder pitStr = new StringBuilder();
        for (int i = 0; i < pits.length; i++) {
            if (i > 0) pitStr.append(',');
            pitStr.append(pits[i]);
        }
        lines.add("PITS=" + pitStr);

        int[] stores = state.getBoard().getStoresSnapshot();
        lines.add("STORES=" + stores[0] + "," + stores[1]);

        for (MoveRecord m : state.getHistory()) {
            lines.add("MOVE=" + m.getTurnNumber() + "|" + escape(m.getPlayerId()) + "|"
                    + escape(m.getPlayerName()) + "|" + m.getPitIndex() + "|"
                    + m.getSeedsSown() + "|" + m.getSeedsCaptured());
        }

        Path parent = targetFile.toAbsolutePath().getParent();
        Path tempFile = null;
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            tempFile = Files.createTempFile(parent, "owari_save_", ".tmp");
            Files.write(tempFile, lines, StandardCharsets.UTF_8);
            try {
                Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // Best-effort cleanup of temp file.
                }
            }
            throw new PersistenceException("Failed to save game to " + targetFile + ": " + e.getMessage(), e);
        }
    }

    public GameState load(Path sourceFile) throws PersistenceException {
        if (sourceFile == null || !Files.exists(sourceFile)) {
            throw new PersistenceException("Save file does not exist: " + sourceFile);
        }

        try {
            List<String> lines = Files.readAllLines(sourceFile, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !HEADER.equals(lines.get(0).trim())) {
                throw new PersistenceException("Unsupported or malformed save file header.");
            }

            GameRuleSet rules = null;
            Player p0 = null, p1 = null;
            Integer turn = null, winner = null;
            Boolean gameOver = null;
            int[] pits = null, stores = null;
            List<MoveRecord> history = new ArrayList<>();

            for (int i = 1; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty()) continue;
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    throw new PersistenceException("Malformed line " + (i + 1) + ": missing '='");
                }
                String key = line.substring(0, eq);
                String val = line.substring(eq + 1);

                switch (key) {
                    case "RULESET" -> rules = parseRuleSet(val);
                    case "P0" -> p0 = parsePlayer(val, 0);
                    case "P1" -> p1 = parsePlayer(val, 1);
                    case "TURN" -> turn = Integer.parseInt(val);
                    case "GAME_OVER" -> gameOver = Boolean.parseBoolean(val);
                    case "WINNER" -> winner = Integer.parseInt(val);
                    case "PITS" -> pits = parseIntArray(val, Board.TOTAL_PITS);
                    case "STORES" -> stores = parseIntArray(val, 2);
                    case "MOVE" -> history.add(parseMove(val));
                    default -> throw new PersistenceException("Unknown key on line " + (i + 1) + ": " + key);
                }
            }

            if (rules == null || p0 == null || p1 == null || turn == null
                    || gameOver == null || winner == null || pits == null || stores == null) {
                throw new PersistenceException("Save file is missing required fields.");
            }

            Board board = new Board(pits, stores);
            if (board.totalSeedsInGame() != Board.TOTAL_SEEDS) {
                throw new PersistenceException("Corrupted board: total seeds must equal 48, found " + board.totalSeedsInGame());
            }

            validateHistory(board, p0, p1, history, turn, gameOver);

            // Fully validated before returning so callers never corrupt active state.
            return new GameState(board, p0, p1, rules, turn, gameOver, winner, history);
        } catch (IOException | IllegalArgumentException e) {
            throw new PersistenceException("Failed to load game: " + e.getMessage(), e);
        }
    }

    private void validateHistory(Board board, Player p0, Player p1,
                                 List<MoveRecord> history, int turn, boolean gameOver) throws PersistenceException {
        for (int i = 0; i < history.size(); i++) {
            MoveRecord m = history.get(i);
            if (m.getTurnNumber() != i + 1) {
                throw new PersistenceException("Non-sequential move number at entry " + (i + 1) + ".");
            }
            int expectedSide = i % 2;
            Player expectedPlayer = (expectedSide == 0) ? p0 : p1;
            if (!m.getPlayerId().equals(expectedPlayer.getId())) {
                throw new PersistenceException("Move #" + m.getTurnNumber() + " references unknown or mismatched player ID.");
            }
            if (!board.isPitOwnedBy(m.getPitIndex(), expectedSide)) {
                throw new PersistenceException("Move #" + m.getTurnNumber() + " references a pit not owned by " + expectedPlayer.getName() + ".");
            }
        }
        if (!history.isEmpty() && !gameOver && turn != (history.size() % 2)) {
            throw new PersistenceException("Saved turn does not match move history length.");
        }
    }

    private GameRuleSet parseRuleSet(String id) throws PersistenceException {
        return switch (id.trim()) {
            case StandardOwareRules.ID -> new StandardOwareRules();
            case RelaxedOwareRules.ID -> new RelaxedOwareRules();
            default -> throw new PersistenceException("Unsupported rule set: " + id);
        };
    }

    private String formatPlayer(Player p) {
        return escape(p.getId()) + "|" + escape(p.getName());
    }

    private Player parsePlayer(String value, int side) throws PersistenceException {
        String[] parts = splitEscaped(value);
        if (parts.length != 2) {
            throw new PersistenceException("Invalid player definition for side " + side);
        }
        return new Player(unescape(parts[0]), unescape(parts[1]), side);
    }

    private MoveRecord parseMove(String value) throws PersistenceException {
        String[] parts = splitEscaped(value);
        if (parts.length != 6) {
            throw new PersistenceException("Malformed MOVE record.");
        }
        return new MoveRecord(
                Integer.parseInt(parts[0]),
                unescape(parts[1]),
                unescape(parts[2]),
                Integer.parseInt(parts[3]),
                Integer.parseInt(parts[4]),
                Integer.parseInt(parts[5])
        );
    }

    private int[] parseIntArray(String value, int expectedLength) throws PersistenceException {
        String[] tokens = value.split(",");
        if (tokens.length != expectedLength) {
            throw new PersistenceException("Expected " + expectedLength + " numbers, found " + tokens.length);
        }
        int[] result = new int[expectedLength];
        for (int i = 0; i < expectedLength; i++) {
            result[i] = Integer.parseInt(tokens[i].trim());
        }
        return result;
    }

    private String escape(String s) {
        return s.replace("\\", "\\\\").replace("|", "\\|").replace("\n", "\\n");
    }

    private String unescape(String s) throws PersistenceException {
        StringBuilder out = new StringBuilder();
        boolean esc = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (esc) {
                if (c == 'n') out.append('\n');
                else out.append(c);
                esc = false;
            } else if (c == '\\') {
                esc = true;
            } else {
                out.append(c);
            }
        }
        if (esc) {
            throw new PersistenceException("Dangling escape character in save file.");
        }
        return out.toString();
    }

    private String[] splitEscaped(String s) throws PersistenceException {
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean esc = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (esc) {
                cur.append('\\').append(c);
                esc = false;
            } else if (c == '\\') {
                esc = true;
            } else if (c == '|') {
                parts.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        if (esc) {
            throw new PersistenceException("Dangling escape character in save file.");
        }
        parts.add(cur.toString());
        return parts.toArray(new String[0]);
    }
}
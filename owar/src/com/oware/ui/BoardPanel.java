package com.oware.ui;

import com.oware.logic.GameService;
import com.oware.model.Board;
import com.oware.model.GameState;
import com.oware.model.HousePit;
import com.oware.model.StorePit;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntConsumer;

public class BoardPanel extends JPanel {
    private final GameService service;
    private final IntConsumer onPitClicked;
    private final Rectangle[] pitBounds = new Rectangle[Board.TOTAL_PITS];
    private int hoveredPit = -1;

    public BoardPanel(GameService service, IntConsumer onPitClicked) {
        this.service = service;
        this.onPitClicked = onPitClicked;
        setPreferredSize(new Dimension(800, 340));
        setBackground(new Color(245, 238, 220));

        PitMouseHandler handler = new PitMouseHandler();
        addMouseListener(handler);
        addMouseMotionListener(handler);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        GameState state = service.getState();
        int w = getWidth();
        int h = getHeight();

        int margin = 20;
        int boardX = margin;
        int boardY = margin;
        int boardW = Math.max(200, w - 2 * margin);
        int boardH = Math.max(160, h - 2 * margin);

        // Wooden board frame
        g2.setColor(new Color(120, 74, 38));
        g2.fillRoundRect(boardX, boardY, boardW, boardH, 30, 30);
        g2.setColor(new Color(82, 48, 24));
        g2.setStroke(new BasicStroke(3));
        g2.drawRoundRect(boardX, boardY, boardW, boardH, 30, 30);

        if (state == null) {
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 18));
            g2.drawString("No active game", w / 2 - 70, h / 2);
            g2.dispose();
            return;
        }

        Board board = state.getBoard();
        int storeW = Math.max(76, boardW / 8);
        int gap = 12;
        int playAreaX = boardX + storeW + gap * 2;
        int playAreaW = Math.max(120, boardW - (storeW + gap * 2) * 2);
        int pitW = Math.max(24, (playAreaW - gap * 5) / 6);
        int pitH = Math.max(40, (boardH - gap * 3) / 2);

        // North Store (left) and South Store (right)
        drawStore(g2, boardX + gap, boardY + gap, storeW, boardH - gap * 2,
                state.getPlayer(1).getName(), board.getStorePit(1),
                state.getCurrentSide() == 1 && !state.isGameOver());
        drawStore(g2, boardX + boardW - storeW - gap, boardY + gap, storeW, boardH - gap * 2,
                state.getPlayer(0).getName(), board.getStorePit(0),
                state.getCurrentSide() == 0 && !state.isGameOver());

        // Top row (North / P2: pits 11 down to 6, left to right)
        for (int col = 0; col < 6; col++) {
            int pitIndex = 11 - col;
            int x = playAreaX + col * (pitW + gap);
            int y = boardY + gap;
            pitBounds[pitIndex] = new Rectangle(x, y, pitW, pitH);
            boolean legal = !state.isGameOver()
                    && state.getCurrentSide() == 1
                    && state.getRules().isMoveLegal(board, 1, pitIndex);
            drawHouse(g2, pitBounds[pitIndex], board.getHouse(pitIndex), legal, pitIndex == hoveredPit);
        }

        // Bottom row (South / P1: pits 0 up to 5, left to right)
        for (int col = 0; col < 6; col++) {
            int pitIndex = col;
            int x = playAreaX + col * (pitW + gap);
            int y = boardY + pitH + gap * 2;
            pitBounds[pitIndex] = new Rectangle(x, y, pitW, pitH);
            boolean legal = !state.isGameOver()
                    && state.getCurrentSide() == 0
                    && state.getRules().isMoveLegal(board, 0, pitIndex);
            drawHouse(g2, pitBounds[pitIndex], board.getHouse(pitIndex), legal, pitIndex == hoveredPit);
        }

        g2.dispose();
    }

    private void drawStore(Graphics2D g2, int x, int y, int w, int h,
                           String playerName, StorePit store, boolean active) {
        g2.setColor(active ? new Color(160, 108, 56) : new Color(96, 58, 28));
        g2.fillRoundRect(x, y, w, h, 24, 24);
        g2.setColor(active ? new Color(255, 224, 130) : new Color(60, 34, 16));
        g2.setStroke(new BasicStroke(active ? 3 : 2));
        g2.drawRoundRect(x, y, w, h, 24, 24);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 12));
        FontMetrics fm = g2.getFontMetrics();
        String shortName = playerName.length() > 10 ? playerName.substring(0, 10) + ".." : playerName;
        g2.drawString(shortName, x + (w - fm.stringWidth(shortName)) / 2, y + 26);

        g2.setColor(new Color(235, 215, 185));
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        fm = g2.getFontMetrics();
        String label = store.getLabel();
        g2.drawString(label, x + (w - fm.stringWidth(label)) / 2, y + 44);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 28));
        fm = g2.getFontMetrics();
        String scoreStr = String.valueOf(store.getSeeds());
        g2.drawString(scoreStr, x + (w - fm.stringWidth(scoreStr)) / 2, y + h / 2 + 16);
    }

    private void drawHouse(Graphics2D g2, Rectangle r, HousePit pit, boolean legal, boolean hovered) {
        Color fill = hovered && legal ? new Color(186, 136, 76) : new Color(92, 54, 26);
        g2.setColor(fill);
        g2.fillOval(r.x, r.y, r.width, r.height);

        g2.setColor(legal ? new Color(255, 230, 140) : new Color(60, 34, 16));
        g2.setStroke(new BasicStroke(legal ? 2.5f : 1.5f));
        g2.drawOval(r.x, r.y, r.width, r.height);

        g2.setColor(new Color(235, 215, 185));
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        FontMetrics fm = g2.getFontMetrics();
        String label = pit.getLabel();
        g2.drawString(label, r.x + (r.width - fm.stringWidth(label)) / 2, r.y + 18);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 24));
        fm = g2.getFontMetrics();
        String text = String.valueOf(pit.getSeeds());
        g2.drawString(text, r.x + (r.width - fm.stringWidth(text)) / 2, r.y + r.height / 2 + 8);
    }

    /** Private inner event-handler class implementing MouseAdapter. */
    private class PitMouseHandler extends MouseAdapter {
        @Override
        public void mouseClicked(MouseEvent e) {
            for (int i = 0; i < Board.TOTAL_PITS; i++) {
                if (pitBounds[i] != null && pitBounds[i].contains(e.getPoint())) {
                    onPitClicked.accept(i);
                    return;
                }
            }
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            int found = -1;
            for (int i = 0; i < Board.TOTAL_PITS; i++) {
                if (pitBounds[i] != null && pitBounds[i].contains(e.getPoint())) {
                    found = i;
                    break;
                }
            }
            if (found != hoveredPit) {
                hoveredPit = found;
                setCursor(found >= 0 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
                repaint();
            }
        }
    }
}
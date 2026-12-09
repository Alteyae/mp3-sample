import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.player.Player;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.util.Arrays;

public class Mp3Player {

    // ---- Color palette (modern dark "music app" look) ----
    private static final Color BG_TOP     = new Color(30, 30, 46);   // deep indigo
    private static final Color BG_BOTTOM  = new Color(17, 17, 27);   // near-black
    private static final Color PANEL_BG   = new Color(24, 24, 37);
    private static final Color ACCENT     = new Color(138, 99, 255); // violet
    private static final Color ACCENT_2   = new Color(99, 179, 255); // blue
    private static final Color TEXT_MAIN  = new Color(235, 235, 245);
    private static final Color TEXT_DIM   = new Color(150, 150, 170);

    private Player player;      // JLayer player that decodes and plays the MP3
    private File selectedSong;  // the song the user picked
    private JLabel titleLabel;  // big "now playing" song name
    private JLabel statusLabel; // small status line underneath
    private VisualizerPanel visualizer;
    private boolean playing = false;

    // ---- Playlist state ----
    private DefaultListModel<File> playlistModel; // all mp3 files, in order
    private JList<File> playlist;                 // the visible list
    private PillButton playButton;                // kept so Prev/Next can update its label
    // When a song is torn down, this says whether the next one should auto-start.
    // true when the song ended on its own; false when the user pressed Stop.
    private volatile boolean advanceOnEnd = false;

    public static void main(String[] args) {
        // Swing windows should be created on the Event Dispatch Thread
        SwingUtilities.invokeLater(() -> new Mp3Player().createGui());
    }

    private void createGui() {
        JFrame frame = new JFrame("Aurora — MP3 Player");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(480, 560);
        frame.setMinimumSize(new Dimension(420, 480));

        // Root panel paints the vertical gradient background.
        GradientPanel root = new GradientPanel();
        root.setLayout(new BorderLayout());
        root.setBorder(new EmptyBorder(28, 28, 24, 28));
        frame.setContentPane(root);

        // ---- Header: app mark + now-playing text ----
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JLabel mark = new JLabel("◉  NOW PLAYING");
        mark.setForeground(ACCENT_2);
        mark.setFont(new Font("SansSerif", Font.BOLD, 12));
        mark.setAlignmentX(Component.LEFT_ALIGNMENT);

        titleLabel = new JLabel("No song selected");
        titleLabel.setForeground(TEXT_MAIN);
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 22));
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        titleLabel.setBorder(new EmptyBorder(6, 0, 0, 0));

        statusLabel = new JLabel("Ready");
        statusLabel.setForeground(TEXT_DIM);
        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        statusLabel.setBorder(new EmptyBorder(4, 0, 0, 0));

        header.add(mark);
        header.add(titleLabel);
        header.add(statusLabel);

        // ---- Visualizer in a rounded "card" ----
        visualizer = new VisualizerPanel();
        RoundedCard visCard = new RoundedCard();
        visCard.setLayout(new BorderLayout());
        visCard.setBorder(new EmptyBorder(14, 14, 14, 14));
        visCard.setPreferredSize(new Dimension(10, 150));
        visCard.add(visualizer, BorderLayout.CENTER);

        // ---- Playlist in its own rounded card ----
        playlistModel = new DefaultListModel<>();
        playlist = new JList<>(playlistModel);
        playlist.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        playlist.setOpaque(false);
        playlist.setFixedCellHeight(34);
        playlist.setCellRenderer(new TrackRenderer());
        // double-click a track to play it immediately
        playlist.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    playSelected();
                }
            }
        });

        JScrollPane scroll = new JScrollPane(playlist);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        RoundedCard listCard = new RoundedCard();
        listCard.setLayout(new BorderLayout());
        listCard.setBorder(new EmptyBorder(8, 10, 8, 10));
        listCard.add(scroll, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setOpaque(false);
        center.setBorder(new EmptyBorder(20, 0, 20, 0));
        center.add(visCard, BorderLayout.NORTH);
        center.add(listCard, BorderLayout.CENTER);

        // ---- Controls ----
        PillButton chooseButton = new PillButton("📁  Open", false);
        PillButton prevButton   = new PillButton("⏮", false);
        playButton              = new PillButton("▶  Play", true);
        PillButton nextButton   = new PillButton("⏭", false);
        PillButton stopButton   = new PillButton("■  Stop", false);

        chooseButton.addActionListener(e -> chooseSong(frame));
        prevButton.addActionListener(e -> step(-1));
        nextButton.addActionListener(e -> step(+1));
        playButton.addActionListener(e -> {
            if (playing) {
                stop();
            } else {
                playSelected();
            }
        });
        stopButton.addActionListener(e -> stop());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttons.setOpaque(false);
        buttons.add(chooseButton);
        buttons.add(prevButton);
        buttons.add(playButton);
        buttons.add(nextButton);
        buttons.add(stopButton);

        root.add(header, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);

        frame.setLocationRelativeTo(null); // center on screen
        frame.setVisible(true);

        loadPlaylist();
    }

    // Set the Play button's label to match playing state. Safe to call anytime.
    private void refreshPlayButton() {
        if (playButton != null) {
            playButton.setText(playing ? "■  Stop" : "▶  Play");
            playButton.repaint();
        }
    }

    // Scan the "songs" folder for .mp3 files and fill the playlist.
    // Resolved relative to the working directory, so it works the same on
    // Mac and Windows. The sample song, if present, is selected first.
    private void loadPlaylist() {
        File dir = new File("songs");
        if (!dir.isDirectory()) dir = new File("."); // fallback: run from song folder
        File[] found = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".mp3"));
        if (found == null) found = new File[0];
        Arrays.sort(found, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

        playlistModel.clear();
        for (File f : found) playlistModel.addElement(f);

        if (playlistModel.isEmpty()) {
            setNowPlaying("No songs found", "Put .mp3 files in this folder, or use Open");
            return;
        }

        // Prefer the sample track; otherwise pick the first.
        int startIdx = 0;
        for (int i = 0; i < playlistModel.size(); i++) {
            if (playlistModel.get(i).getName().contains("Waiting Room")) { startIdx = i; break; }
        }
        playlist.setSelectedIndex(startIdx);
        playlist.ensureIndexIsVisible(startIdx);
        selectedSong = playlistModel.get(startIdx);
        setNowPlaying(prettyName(selectedSong), "Ready to play");
    }

    // "Open" now adds a file (possibly from elsewhere) to the playlist and
    // selects it, rather than replacing the single song.
    private void chooseSong(JFrame frame) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("MP3 files", "mp3"));
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            File f = chooser.getSelectedFile();
            // avoid duplicates
            int idx = -1;
            for (int i = 0; i < playlistModel.size(); i++) {
                if (playlistModel.get(i).getAbsolutePath().equals(f.getAbsolutePath())) { idx = i; break; }
            }
            if (idx < 0) {
                playlistModel.addElement(f);
                idx = playlistModel.size() - 1;
            }
            playlist.setSelectedIndex(idx);
            playlist.ensureIndexIsVisible(idx);
            selectedSong = f;
            setNowPlaying(prettyName(selectedSong), "Ready to play");
        }
    }

    // Play whatever is currently selected in the playlist.
    private void playSelected() {
        int idx = playlist.getSelectedIndex();
        if (idx < 0 && !playlistModel.isEmpty()) {
            idx = 0;
            playlist.setSelectedIndex(0);
        }
        if (idx < 0) {
            JOptionPane.showMessageDialog(null, "No song to play.");
            return;
        }
        selectedSong = playlistModel.get(idx);
        play();
    }

    // Move selection by delta (-1 prev, +1 next), wrapping around, and play.
    private void step(int delta) {
        int n = playlistModel.size();
        if (n == 0) return;
        int idx = playlist.getSelectedIndex();
        if (idx < 0) idx = 0;
        idx = ((idx + delta) % n + n) % n; // wrap
        playlist.setSelectedIndex(idx);
        playlist.ensureIndexIsVisible(idx);
        selectedSong = playlistModel.get(idx);
        play();
    }

    private void play() {
        if (selectedSong == null) {
            JOptionPane.showMessageDialog(null, "Choose a song first!");
            return;
        }
        stop(); // stop anything already playing (sets advanceOnEnd = false)

        try {
            FileInputStream fis = new FileInputStream(selectedSong);
            player = new Player(new BufferedInputStream(fis));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(null, "Could not open file: " + ex.getMessage());
            return;
        }

        playing = true;
        advanceOnEnd = true;            // if THIS song ends on its own, go next
        final Player thisPlayer = player; // capture so a late callback can tell
                                          // if it's still the current player

        // play() blocks until the song ends, so run it on its own thread
        // otherwise the window would freeze
        new Thread(() -> {
            try {
                thisPlayer.play();
            } catch (JavaLayerException ex) {
                ex.printStackTrace();
            } finally {
                SwingUtilities.invokeLater(() -> {
                    // Ignore if we've already moved on to a different player
                    // (e.g. user pressed Stop, which swapped/closed it).
                    if (player != thisPlayer) return;
                    playing = false;
                    visualizer.setActive(false);
                    refreshPlayButton();
                    if (advanceOnEnd) {
                        setNowPlaying(prettyName(selectedSong), "Up next…");
                        step(+1); // auto-advance to the next track
                    } else {
                        setNowPlaying(prettyName(selectedSong), "Finished");
                    }
                });
            }
        }).start();

        setNowPlaying(prettyName(selectedSong), "Playing…");
        visualizer.setActive(true);
        refreshPlayButton();
        playlist.repaint(); // update the ▶ marker on the now-playing row
    }

    private void stop() {
        advanceOnEnd = false; // a manual stop must NOT trigger auto-advance
        if (player != null) {
            player.close();
            player = null;
            if (selectedSong != null) {
                setNowPlaying(prettyName(selectedSong), "Stopped");
            }
        }
        playing = false;
        if (visualizer != null) {
            visualizer.setActive(false);
        }
        refreshPlayButton();
        if (playlist != null) playlist.repaint();
    }

    private void setNowPlaying(String title, String status) {
        if (titleLabel != null) titleLabel.setText(title);
        if (statusLabel != null) statusLabel.setText(status);
    }

    // Strip the ".mp3" extension for a cleaner title.
    private static String prettyName(File f) {
        String n = f.getName();
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }

    // ===================================================================
    //  Playlist row renderer: clean track name, accent highlight on the
    //  selected row, and a ▶ marker on the track that's currently playing.
    // ===================================================================
    private class TrackRenderer extends JLabel implements ListCellRenderer<File> {
        TrackRenderer() {
            setOpaque(true);
            setBorder(new EmptyBorder(6, 12, 6, 12));
            setFont(new Font("SansSerif", Font.PLAIN, 14));
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends File> list, File value,
                int index, boolean isSelected, boolean cellHasFocus) {
            boolean isCurrent = playing && value.equals(selectedSong);
            String name = prettyName(value);
            setText((isCurrent ? "▶  " : "") + name);

            if (isSelected) {
                setOpaque(true);
                setBackground(new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), 70));
                setForeground(TEXT_MAIN);
            } else {
                setOpaque(false); // let the card's dark background show through
                setForeground(isCurrent ? ACCENT_2 : TEXT_DIM);
            }
            setFont(new Font("SansSerif", isCurrent ? Font.BOLD : Font.PLAIN, 14));
            return this;
        }
    }

    // ===================================================================
    //  Vertical-gradient background panel (the window body).
    // ===================================================================
    private static class GradientPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setPaint(new GradientPaint(0, 0, BG_TOP, 0, getHeight(), BG_BOTTOM));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ===================================================================
    //  Rounded translucent "card" that holds the visualizer.
    // ===================================================================
    private static class RoundedCard extends JPanel {
        RoundedCard() { setOpaque(false); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            int arc = 22;
            g2.setColor(PANEL_BG);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            // subtle border
            g2.setColor(new Color(255, 255, 255, 22));
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ===================================================================
    //  Custom pill-shaped button with hover + accent styling.
    // ===================================================================
    private static class PillButton extends JButton {
        private boolean hover = false;
        private final boolean primary;

        PillButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setForeground(TEXT_MAIN);
            setFont(new Font("SansSerif", Font.BOLD, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(11, 22, 11, 22));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e)  { hover = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            int arc = h; // fully rounded ends

            if (primary) {
                // gradient-filled accent button
                GradientPaint gp = new GradientPaint(0, 0, ACCENT, w, 0, ACCENT_2);
                g2.setPaint(gp);
                g2.fillRoundRect(0, 0, w, h, arc, arc);
                if (hover) {
                    g2.setColor(new Color(255, 255, 255, 40));
                    g2.fillRoundRect(0, 0, w, h, arc, arc);
                }
            } else {
                // subtle outlined button
                g2.setColor(hover ? new Color(255, 255, 255, 28)
                                  : new Color(255, 255, 255, 16));
                g2.fillRoundRect(0, 0, w, h, arc, arc);
                g2.setColor(new Color(255, 255, 255, 40));
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, w - 1, h - 1, arc, arc);
            }
            g2.dispose();
            super.paintComponent(g); // paints the text/label on top
        }
    }

    // ===================================================================
    //  Animated bar visualizer with glow + reflection.
    //  Not tied to real audio frequencies (JLayer doesn't expose live
    //  samples easily); each bar drifts toward a random target while
    //  playing for a lively "equalizer" feel, and eases down when stopped.
    // ===================================================================
    private static class VisualizerPanel extends JComponent {
        private static final int BAR_COUNT = 28;
        private final double[] levels = new double[BAR_COUNT];
        private final double[] targets = new double[BAR_COUNT];
        private final java.util.Random rng = new java.util.Random();
        private final Timer timer;
        private boolean active = false;

        VisualizerPanel() {
            setOpaque(false);
            timer = new Timer(28, e -> tick()); // ~35 fps
            timer.start();
        }

        void setActive(boolean on) {
            this.active = on;
            for (int i = 0; i < BAR_COUNT; i++) {
                targets[i] = on ? 0.2 + rng.nextDouble() * 0.8 : 0.04;
            }
        }

        private void tick() {
            boolean moving = false;
            for (int i = 0; i < BAR_COUNT; i++) {
                if (active && rng.nextInt(6) == 0) {
                    targets[i] = 0.15 + rng.nextDouble() * 0.85;
                }
                levels[i] += (targets[i] - levels[i]) * 0.3;
                if (Math.abs(targets[i] - levels[i]) > 0.001) moving = true;
            }
            if (active || moving) repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int baseline = (int) (h * 0.72);   // bars grow up from here
            int maxBar = baseline - 6;

            int gap = 5;
            int barWidth = Math.max(2, (w - gap * (BAR_COUNT + 1)) / BAR_COUNT);
            int x = gap;

            for (int i = 0; i < BAR_COUNT; i++) {
                int barHeight = (int) (levels[i] * maxBar);
                if (barHeight < 3) barHeight = 3;
                int y = baseline - barHeight;

                // color shifts violet -> blue across the panel
                float t = (float) i / (BAR_COUNT - 1);
                Color c = blend(ACCENT, ACCENT_2, t);

                // glow
                g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 60));
                g2.fillRoundRect(x - 2, y - 2, barWidth + 4, barHeight + 4, 8, 8);

                // bar
                g2.setColor(c);
                g2.fillRoundRect(x, y, barWidth, barHeight, 6, 6);

                // reflection below the baseline, fading out
                int reflH = (int) (barHeight * 0.4);
                RoundRectangle2D refl = new RoundRectangle2D.Float(
                        x, baseline + 3, barWidth, reflH, 6, 6);
                Shape oldClip = g2.getClip();
                g2.setClip(refl);
                g2.setPaint(new GradientPaint(
                        0, baseline + 3, new Color(c.getRed(), c.getGreen(), c.getBlue(), 70),
                        0, baseline + 3 + reflH, new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)));
                g2.fill(refl);
                g2.setClip(oldClip);

                x += barWidth + gap;
            }
            g2.dispose();
        }

        private static Color blend(Color a, Color b, float t) {
            return new Color(
                    (int) (a.getRed()   + (b.getRed()   - a.getRed())   * t),
                    (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                    (int) (a.getBlue()  + (b.getBlue()  - a.getBlue())  * t));
        }
    }
}

package com.myspazapos.pos.setup;

import com.myspazapos.pos.util.Animation;
import com.myspazapos.pos.util.AppIcon;
import com.myspazapos.pos.util.Brand;
import com.myspazapos.pos.util.Ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * The opening screen: the product mark, the name, and a thin progress line.
 *
 * <p>Deliberately almost empty. An earlier version carried a screenshot of the application, ten
 * lines of unrelated status text and five seconds of simulated work; it read as a placeholder. A
 * splash has one job - confirm the app is starting - so it shows the logo and nothing else.
 */
public class SplashScreen extends JDialog {

    private static final int WIDTH = 460;
    private static final int HEIGHT = 320;

    private final JProgressBar progress = new JProgressBar();

    public SplashScreen(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        setUndecorated(true);
        build();
        setSize(WIDTH, HEIGHT);
        setLocationRelativeTo(null);
    }

    private void build() {
        // A thin hairline frame keeps a white dialog from dissolving into a white desktop.
        JPanel root = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Brand.SURFACE);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    g2.setColor(Brand.BORDER);
                    g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
                } finally {
                    g2.dispose();
                }
            }
        };
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));

        JPanel centre = new JPanel();
        centre.setOpaque(false);
        centre.setLayout(new BoxLayout(centre, BoxLayout.Y_AXIS));

        JLabel mark = new JLabel();
        mark.setAlignmentX(CENTER_ALIGNMENT);
        mark.setHorizontalAlignment(SwingConstants.CENTER);
        mark.setIcon(AppIcon.icon(88));

        JLabel name = new JLabel("MySpazaPOS");
        name.setAlignmentX(CENTER_ALIGNMENT);
        name.setFont(new Font(Brand.FAMILY, Font.BOLD, 24));
        name.setForeground(Brand.TEXT);

        JLabel tagline = new JLabel("Simplify your hustle. Secure your bag.");
        tagline.setAlignmentX(CENTER_ALIGNMENT);
        tagline.setFont(Brand.body());
        tagline.setForeground(Brand.TEXT_MUTED);

        centre.add(Box.createVerticalGlue());
        centre.add(mark);
        centre.add(Box.createVerticalStrut(18));
        centre.add(name);
        centre.add(Box.createVerticalStrut(6));
        centre.add(tagline);
        centre.add(Box.createVerticalStrut(28));

        progress.setAlignmentX(CENTER_ALIGNMENT);
        progress.setIndeterminate(false);
        progress.setMinimum(0);
        progress.setMaximum(100);
        progress.setValue(0);
        progress.setPreferredSize(new Dimension(180, 6));
        progress.setMaximumSize(new Dimension(180, 6));
        progress.setBorderPainted(false);
        progress.setBackground(Brand.SURFACE_ALT);
        progress.setForeground(Brand.PRIMARY);
        centre.add(progress);
        centre.add(Box.createVerticalGlue());

        root.add(centre, BorderLayout.CENTER);
        setContentPane(root);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        Animation.reveal(this);
        // Progress is paced by the caller finishing, not by a fixed delay: it eases to 90% and the
        // last stretch completes when finish() is called, so the splash never outlives the work.
        final long started = System.currentTimeMillis();
        Timer timer = new Timer(16, e -> {
            long elapsed = System.currentTimeMillis() - started;
            int value = (int) Math.min(90, elapsed * 90 / 900);
            progress.setValue(Math.max(progress.getValue(), value));
        });
        timer.start();
    }

    /**
     * Completes the progress line, fades the splash out and disposes it.
     *
     * @param after optional action to run once it is gone, typically showing the main window
     */
    public void finish(Runnable after) {
        progress.setValue(100);
        Animation.fadeOut(this, () -> {
            dispose();
            if (after != null) {
                after.run();
            }
        });
    }
}

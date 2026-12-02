import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.*;

// =====================================================================
// Завдання 1 (варіант 7): капітальні та дерев'яні будинки, два потоки
// =====================================================================

class Building {
    final boolean wooden;
    double x, y, tx, ty;
    boolean moving;

    Building(boolean wooden, double x, double y, double tx, double ty, boolean moving) {
        this.wooden = wooden;
        this.x = x;
        this.y = y;
        this.tx = tx;
        this.ty = ty;
        this.moving = moving;
    }

    void step(double dist) {
        if (!moving) return;
        double dx = tx - x, dy = ty - y;
        double d = Math.hypot(dx, dy);
        if (d <= dist) {
            x = tx;
            y = ty;
            moving = false;
        } else {
            x += dx / d * dist;
            y += dy / d * dist;
        }
    }
}

class BuildingWorld extends JPanel {
    static final int W = 800, H = 500;
    final List<Building> buildings = new ArrayList<>();

    BuildingWorld() {
        setPreferredSize(new Dimension(W, H));
        setBackground(Color.WHITE);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new Color(220, 230, 250));
        g2.fillRect(0, 0, W / 2, H / 2);
        g2.setColor(new Color(250, 235, 215));
        g2.fillRect(W / 2, H / 2, W / 2, H / 2);
        g2.setColor(Color.GRAY);
        g2.drawRect(0, 0, W / 2, H / 2);
        g2.drawRect(W / 2, H / 2, W / 2 - 1, H / 2 - 1);
        g2.drawString("Зона капітальних будинків", 10, 18);
        g2.drawString("Зона дерев'яних будинків", W / 2 + 10, H / 2 + 18);
        synchronized (buildings) {
            for (Building b : buildings) {
                int x = (int) b.x, y = (int) b.y;
                if (b.wooden) {
                    g2.setColor(new Color(139, 90, 43));
                    g2.fillRect(x - 9, y - 4, 18, 13);
                    g2.setColor(new Color(100, 50, 20));
                    g2.fillPolygon(new int[]{x - 11, x, x + 11}, new int[]{y - 4, y - 13, y - 4}, 3);
                } else {
                    g2.setColor(new Color(90, 100, 120));
                    g2.fillRect(x - 8, y - 14, 16, 24);
                    g2.setColor(Color.WHITE);
                    for (int i = 0; i < 3; i++) {
                        g2.fillRect(x - 5, y - 11 + i * 7, 4, 4);
                        g2.fillRect(x + 1, y - 11 + i * 7, 4, 4);
                    }
                }
            }
        }
    }
}

class BuildingThread extends Thread {
    private final BuildingWorld world;
    private final boolean wooden;
    private final double speed;     
    private final long spawnMs;     
    private final int maxCount;
    private final Random rnd = new Random();
    private final List<Building> own = new ArrayList<>();

    BuildingThread(String name, BuildingWorld world, boolean wooden, double speed, long spawnMs, int maxCount) {
        super(name);
        this.world = world;
        this.wooden = wooden;
        this.speed = speed;
        this.spawnMs = spawnMs;
        this.maxCount = maxCount;
        setPriority(Thread.NORM_PRIORITY);   
        setDaemon(true);
    }

    private void spawn() {
        int w = BuildingWorld.W, h = BuildingWorld.H;
        int zx = wooden ? w / 2 : 0, zy = wooden ? h / 2 : 0;
        double x = rnd.nextDouble() * w, y = rnd.nextDouble() * h;
        double tx = zx + rnd.nextDouble() * (w / 2.0), ty = zy + rnd.nextDouble() * (h / 2.0);
        boolean inZone = x >= zx && x < zx + w / 2 && y >= zy && y < zy + h / 2;
        Building b = new Building(wooden, x, y, tx, ty, !inZone);
        synchronized (world.buildings) {
            world.buildings.add(b);
        }
        own.add(b);
    }

    @Override
    public void run() {
        long last = System.nanoTime(), lastSpawn = last;
        while (!isInterrupted()) {
            long now = System.nanoTime();
            double dt = (now - last) / 1e9;
            last = now;
            if ((now - lastSpawn) / 1e6 >= spawnMs && own.size() < maxCount) {
                spawn();
                lastSpawn = now;
            }
            synchronized (world.buildings) {
                for (Building b : own) b.step(speed * dt);
            }
            world.repaint();
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                break;
            }
        }
    }
}

class BuildingsFrame extends JFrame {
    private static final double V = 120;     
    private static final long N = 1500;      
    private static final int MAX = 25;       

    private final BuildingWorld world = new BuildingWorld();
    private final JLabel info = new JLabel(" ", SwingConstants.CENTER);
    private final BuildingThread capitalThread = new BuildingThread("Капітальні", world, false, V, N, MAX);
    private final BuildingThread woodenThread = new BuildingThread("Дерев'яні", world, true, V, N, MAX);

    BuildingsFrame() {
        super("Завдання 1: капітальні та дерев'яні будинки");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        add(world, BorderLayout.CENTER);
        add(info, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(null);
        Timer t = new Timer(300, e -> updateInfo());
        t.start();
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                t.stop();
                capitalThread.interrupt();
                woodenThread.interrupt();
            }
        });
        capitalThread.start();
        woodenThread.start();
    }

    private void updateInfo() {
        int c = 0, cm = 0, w = 0, wm = 0;
        synchronized (world.buildings) {
            for (Building b : world.buildings) {
                if (b.wooden) {
                    w++;
                    if (b.moving) wm++;
                } else {
                    c++;
                    if (b.moving) cm++;
                }
            }
        }
        info.setText("Капітальні: " + c + " (рухаються: " + cm + ")    Дерев'яні: " + w + " (рухаються: " + wm + ")");
    }
}

// =====================================================================
// Завдання 2 (варіант 12 -> 2): бджоли-робітники та трутні
// =====================================================================

class Bee {
    enum Kind {WORKER, DRONE}

    final Kind kind;
    double x, y;
    final double startX, startY;   
    boolean toHive = true;         
    double angle;                  
    double timer;                  
    Bee(Kind kind, double x, double y) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.startX = x;
        this.startY = y;
    }
}

class BeeField extends JPanel {
    static final int W = 800, H = 500;
    final List<Bee> bees = new ArrayList<>();

    BeeField() {
        setPreferredSize(new Dimension(W, H));
        setBackground(new Color(235, 245, 225));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // вулик у куті (0, 0)
        g2.setColor(new Color(200, 140, 40));
        g2.fillArc(-40, -40, 80, 80, 270, 90);
        g2.setColor(Color.DARK_GRAY);
        g2.drawString("Вулик", 8, 52);
        synchronized (bees) {
            for (Bee b : bees) {
                int x = (int) b.x, y = (int) b.y;
                if (b.kind == Bee.Kind.WORKER) {
                    g2.setColor(new Color(170, 210, 245));
                    g2.fillOval(x - 8, y - 11, 8, 8);
                    g2.fillOval(x, y - 11, 8, 8);
                    g2.setColor(new Color(245, 190, 20));
                    g2.fillOval(x - 8, y - 5, 16, 11);
                    g2.setColor(Color.BLACK);
                    g2.fillRect(x - 2, y - 5, 3, 11);
                } else {
                    g2.setColor(new Color(215, 230, 245));
                    g2.fillOval(x - 10, y - 14, 10, 10);
                    g2.fillOval(x, y - 14, 10, 10);
                    g2.setColor(new Color(160, 95, 40));
                    g2.fillOval(x - 11, y - 6, 22, 14);
                    g2.setColor(Color.BLACK);
                    g2.fillRect(x - 3, y - 6, 3, 14);
                }
            }
        }
    }
}

abstract class BaseAI extends Thread {
    protected final BeeField field;
    protected final Bee.Kind kind;
    protected final double speed;
    private volatile boolean running = true;   
    private boolean paused = false;            

    BaseAI(String name, BeeField field, Bee.Kind kind, double speed) {
        super(name);
        this.field = field;
        this.kind = kind;
        this.speed = speed;
        setPriority(Thread.NORM_PRIORITY);   
        setDaemon(true);
    }

    public synchronized void pauseWork() {
        paused = true;
    }

    public synchronized void resumeWork() {
        paused = false;
        notifyAll();
    }

    public void shutdown() {
        running = false;
        interrupt();
    }

    protected abstract void update(double dt);

    @Override
    public void run() {
        long last = System.nanoTime();
        try {
            while (running) {
                boolean wasPaused = false;
                synchronized (this) {
                    while (paused && running) {
                        wasPaused = true;
                        wait();
                    }
                }
                long now = System.nanoTime();
                if (wasPaused) last = now;    
                double dt = (now - last) / 1e9;
                last = now;
                synchronized (field.bees) {
                    update(dt);
                }
                field.repaint();              
                Thread.sleep(20);
            }
        } catch (InterruptedException e) {
        }
    }
}

class WorkerAI extends BaseAI {
    WorkerAI(BeeField field, double speed) {
        super("Робітники", field, Bee.Kind.WORKER, speed);
    }

    @Override
    protected void update(double dt) {
        double dist = speed * dt;
        for (Bee b : field.bees) {
            if (b.kind != kind) continue;
            double tx = b.toHive ? 0 : b.startX;
            double ty = b.toHive ? 0 : b.startY;
            double dx = tx - b.x, dy = ty - b.y;
            double d = Math.hypot(dx, dy);
            if (d <= dist) {
                b.x = tx;
                b.y = ty;
                b.toHive = !b.toHive;         
            } else {
                b.x += dx / d * dist;
                b.y += dy / d * dist;
            }
        }
    }
}

class DroneAI extends BaseAI {
    private final double interval;
    private final java.util.Random rnd = new java.util.Random();

    DroneAI(BeeField field, double speed, double intervalSec) {
        super("Трутні", field, Bee.Kind.DRONE, speed);
        this.interval = intervalSec;
    }

    @Override
    protected void update(double dt) {
        double dist = speed * dt;
        for (Bee b : field.bees) {
            if (b.kind != kind) continue;
            b.timer += dt;
            if (b.timer >= interval) {
                b.angle = rnd.nextDouble() * 2 * Math.PI;
                b.timer = 0;
            }
            b.x += Math.cos(b.angle) * dist;
            b.y += Math.sin(b.angle) * dist;
            if (b.x < 0 || b.x > BeeField.W) {
                b.x = Math.max(0, Math.min(BeeField.W, b.x));
                b.angle = Math.PI - b.angle;
            }
            if (b.y < 0 || b.y > BeeField.H) {
                b.y = Math.max(0, Math.min(BeeField.H, b.y));
                b.angle = -b.angle;
            }
        }
    }
}

class BeesFrame extends JFrame {
    private static final double V = 100;      
    private static final double N = 2;        
    private static final int COUNT = 6;       

    private final BeeField field = new BeeField();
    private final WorkerAI workerAI = new WorkerAI(field, V);
    private final DroneAI droneAI = new DroneAI(field, V, N);

    BeesFrame() {
        super("Завдання 2: бджоли-робітники та трутні");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        java.util.Random rnd = new java.util.Random();
        for (int i = 0; i < COUNT; i++) {
            field.bees.add(new Bee(Bee.Kind.WORKER, 100 + rnd.nextInt(BeeField.W - 120), 100 + rnd.nextInt(BeeField.H - 120)));
            Bee d = new Bee(Bee.Kind.DRONE, rnd.nextInt(BeeField.W), rnd.nextInt(BeeField.H));
            d.angle = rnd.nextDouble() * 2 * Math.PI;
            field.bees.add(d);
        }
        JPanel control = new JPanel(new GridLayout(2, 1));
        control.add(createRow("Робітники:", workerAI));
        control.add(createRow("Трутні:", droneAI));
        add(field, BorderLayout.CENTER);
        add(control, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(null);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                workerAI.shutdown();
                droneAI.shutdown();
            }
        });
        workerAI.start();
        droneAI.start();
    }

    private JPanel createRow(String title, BaseAI ai) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        JButton pause = new JButton("Пауза");
        JButton resume = new JButton("Продовжити");
        JComboBox<String> prio = new JComboBox<>(new String[]{"MIN_PRIORITY", "NORM_PRIORITY", "MAX_PRIORITY"});
        prio.setSelectedIndex(1);
        JLabel state = new JLabel();
        pause.addActionListener(e -> ai.pauseWork());
        resume.addActionListener(e -> ai.resumeWork());
        prio.addActionListener(e -> {
            switch (prio.getSelectedIndex()) {
                case 0 -> ai.setPriority(Thread.MIN_PRIORITY);
                case 1 -> ai.setPriority(Thread.NORM_PRIORITY);
                default -> ai.setPriority(Thread.MAX_PRIORITY);
            }
        });
        new Timer(200, e -> state.setText("Стан: " + ai.getState() + ", пріоритет: " + ai.getPriority())).start();
        p.add(new JLabel(title));
        p.add(pause);
        p.add(resume);
        p.add(new JLabel("Пріоритет:"));
        p.add(prio);
        p.add(state);
        return p;
    }
}

public class Main {
    static void showMenu() {
        JFrame f = new JFrame("Лабораторна робота №7");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setLayout(new GridLayout(4, 1, 10, 10));
        ((JComponent) f.getContentPane()).setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
        JLabel title = new JLabel("Оберіть завдання", SwingConstants.CENTER);
        JButton b1 = new JButton("Завдання 1 (будинки, варіант 7)");
        JButton b2 = new JButton("Завдання 2 (бджоли, варіант 12)");
        JButton exit = new JButton("Вихід");
        b1.addActionListener(e -> new BuildingsFrame().setVisible(true));
        b2.addActionListener(e -> new BeesFrame().setVisible(true));
        exit.addActionListener(e -> System.exit(0));
        f.add(title);
        f.add(b1);
        f.add(b2);
        f.add(exit);
        f.pack();
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                    if (info.getName().equals("Nimbus")) UIManager.setLookAndFeel(info.getClassName());
                }
            } catch (Exception ignored) {
            }
            showMenu();
        });
    }
}

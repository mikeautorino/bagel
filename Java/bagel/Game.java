package bagel;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferStrategy;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 *  Main class to be extended for game projects.
 *  Creates the window, handles {@link Input} and {@link Group} objects, 
 *    and manages the life cycle of the game (initialization and game loop). 
 */
public class Game
{
    /**
	 * default width of game canvas. may change if desired.
	 */
	public static int windowWidth = 800;
	
	/**
	 * default height of game canvas. may change if desired.
	 */
	public static int windowHeight = 600;

    public String windowTitle = "Game";

    // list of groups, each of which contains a list of sprites 
    //   (to stay organized)
    public Group group;
    
    /**
     * timestamp for start of previous game loop; used to calculate {@link #deltaTime}
     */
	public long previousTime;

	/**
	 * amount of time that has passed since the last iteration of the game loop
	 */
	public double deltaTime; 

	/**
	 * amount of time that has passed since game started
	 */
	public double elapsedTime; 

    // FPS analyze data
    public int countFPS;
    public double timerFPS;

    public JFrame window;
    public Canvas canvas;

    public Input input;


    /**
     * Initialize objects used in this game.
     * This method must be overridden by the specific game extending this class.
     */
	public void create()
    {  }

	/**
	 * Update objects used in this game.
	 * Called 60 times per second when possible.
	 * This method must be overridden by the specific game extending this class. 
	 * @param dt amount of time that has passed since the last iteration of the game loop
	 */
	public void update(double dt)
    {  }

    /**
     * An object that extends the Game class must be created in the main method to be used as a static reference.
     * Methods such as setWindowTitle, setWindowSize and start can be called on this new object.
     */
    public Game()
    {

    }

    /**
     * Defines the title of the game's window.
     * @param title The string that will be dispalyed as the window's title
     */
    public void setWindowTitle(String title)
    {
        windowTitle = title;
    }

    /**
     * Defines the width and height of the game's window
     * @param width zero-based width of the window
     * @param height zero-based height of the winodw
     */
    public void setWindowSize(int width, int height)
    {
        windowWidth = width;
        windowHeight = height;
    }

	/**
	 *  Initializes the window, Input and Group objects, 
	 *  and manages the life cycle of the game (initialization and game loop).
	 */
    public void start()
    {
        // create UI on EDT
        Game self = this;

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame(windowTitle);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setResizable(false);

            this.canvas = new Canvas();
            this.canvas.setSize(Game.windowWidth, Game.windowHeight);
            this.canvas.setFocusable(true);

            frame.add(this.canvas);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

            this.input = new Input(this.canvas);
            this.canvas.requestFocusInWindow();

            // initialize the group list used by Game
            this.group = new Group();

            // Initialize previousTime and start game loop on a new thread
            this.previousTime = System.nanoTime();

            // create buffer strategy for smooth rendering
            this.canvas.createBufferStrategy(2);
            final BufferStrategy bs = this.canvas.getBufferStrategy();

            Thread loop = new Thread(() -> {
                while (true) {
                    long currentTime = System.nanoTime();
                    self.deltaTime = (currentTime - self.previousTime) / 1_000_000_000.0;
                    self.previousTime = currentTime;

                    // process input
                    self.input.update();

                    // update game state (user-defined)
                    self.group.act(self.deltaTime);
                    update(self.deltaTime);

                    // render: draw all sprites in all groups
                    Graphics g = bs.getDrawGraphics();
                    try {
                        Graphics2D g2 = (Graphics2D) g;
                        g2.setColor(Color.GRAY);
                        g2.fillRect(0, 0, Game.windowWidth, Game.windowHeight);

                        self.group.draw(g2);
                    } finally {
                        g.dispose();
                    }
                    if (!bs.contentsLost()) {
                        bs.show();
                    }

                    // sleep to cap frame rate ~60 FPS
                    try {
                        Thread.sleep(16);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }, "Game-Loop");

            this.create();

            // Initialize previousTime and start game loop on a new thread
            this.previousTime = System.nanoTime();
            loop.setDaemon(true);
            loop.start();
        });
    }
}
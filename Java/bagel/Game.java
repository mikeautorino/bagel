package bagel;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferStrategy;
import java.util.ArrayList;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 *  Main class to be extended for game projects.
 *  Creates the window, handles {@link Input} and {@link Group} objects, 
 *    and manages the life cycle of the game (initialization and game loop). 
 */
public abstract class Game 
{
    /**
	 * default width of game canvas. may change if desired.
	 */
	public static int windowWidth = 800;
	
	/**
	 * default height of game canvas. may change if desired.
	 */
	public static int windowHeight = 600;

    public String windowTitle = "";

    // list of groups, each of which contains a list of sprites 
    //   (to stay organized)
    public ArrayList<Group> groupList;
    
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
	public abstract void initialize();

	/**
	 * Update objects used in this game.
	 * Called 60 times per second when possible.
	 * This method must be overridden by the specific game extending this class. 
	 * @param dt amount of time that has passed since the last iteration of the game loop
	 */
	public abstract void update(double dt);

    public Game()
    {

    }

    public void setWindowTitle(String title)
    {
        windowTitle = title;
    }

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
            JFrame frame = new JFrame("Game");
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
            this.groupList = new ArrayList<Group>();

            this.initialize();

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
                    update(self.deltaTime);

                    // render: draw all sprites in all groups
                    Graphics g = bs.getDrawGraphics();
                    try {
                        Graphics2D g2 = (Graphics2D) g;
                        g2.setColor(Color.GRAY);
                        g2.fillRect(0, 0, Game.windowWidth, Game.windowHeight);

                        for (Group gObj : groupList) {
                            for ( Sprite s : gObj.getSpriteList() ) {
                                s.draw(g2);
                            }
                        }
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
            loop.setDaemon(true);
            loop.start();
        });
    }

    // methods for interacting with groups
    
    /**
     * Create a new group, and add it to the list of all groups.
     * @param groupName the name of the group
     * @return the group that was created
     */
    public Group createGroup(String groupName)
    {
        Group g = new Group(groupName);
        groupList.add(g);
        return g;
    }
    
    /**
     * Get the group with the given name from the list of all groups.
     * @param groupName the name of the group
     * @return the group with the given name
     */
    public Group getGroup(String groupName)
    {
        for (Group g : groupList)
        {
            if ( g.getName().equals(groupName) )
                return g;
        }
        
        // if this line is reached, there is no group with that name
        
        // option 1: print message in Java console
        // System.out.println("There is no group with the name: " + groupName);

        // option 2: print message as an error (red font)
        // System.err.println("There is no group with the name: " + groupName);

        // option 3: print error and stop program (throw Exception)
        throw new RuntimeException("There is no group with the name: " + groupName);
    }
    
    /**
     * Add a sprite to the group with the given name.
     * @param sprite sprite to be added
     * @param groupName name of the group to add the sprite to
     */
    public void addSpriteToGroup(Sprite sprite, String groupName)
    {
        getGroup( groupName ).addSprite( sprite );
    }

    /**
     * Remove a sprite from the group with the given name
     * @param sprite the sprite to be removed
     * @param groupName name of the group that the sprite is in
     */
    public void removeSpriteFromGroup(Sprite sprite, String groupName)
    {
        getGroup( groupName ).removeSprite( sprite );
    }
    
    /**
     * Get the list of sprites in the group with the given name;
     *   useful in for-loops, when interacting with a specific type of sprite.
     * @param groupName the name of the group
     * @return the list of sprites in that group
     */
    public ArrayList<Sprite> getGroupSpriteList(String groupName)
    {
        return getGroup( groupName ).getSpriteList();
    }

    /**
     * Return the number of sprites in the group with the given name
     * @param groupName the name of the group
     * @return the number of sprites in the group's sprite list
     */
    public int getGroupSpriteCount(String groupName)
    {
        return getGroup( groupName ).getSpriteCount();
    }
}

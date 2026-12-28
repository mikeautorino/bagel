package bagel;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;

//TODO: Finish physics, animations, audio

public class Sprite
{
    // core properties
	
	/**
	 * position of the origin point of sprite
	 */
	public Vector position;
	
	/**
	 * image displayed when rendering this sprite
	 */
	Texture texture;
	
	/**
	 * width of sprite
	 */
	public double width;
	
	/**
	 * height of sprite
	 */
	public double height;
	
	/**
	 * determines if sprite will be visible
	 */
	public boolean visible;

	/**
	 * shape used for collision
	 */
	Rectangle boundary;

	// graphics properties
	
	/**
	 * angle of rotation of the texture
	 */
	public double angle;
	
	/**
	 * amount of transparency; value from 0.0 (fully transparent) to 1.0 (fully opaque)
	 */
	public double opacity; 
	
	/**
	 *  determines whether texture is reversed along the x direction
	 */
	public boolean mirrored;
	
	/**
	 *  determines whether texture is reversed along the y direction
	 */
	public boolean flipped;

	// physics
	
	/**
	 *  stores physics-related data (acceleration, maximum speed, deceleration)
	 */
	public Physics physics;

	// actions
	
	/**
	 *  list of {@link Action} objects attached to this sprite
	 */
	public ArrayList<Action> actionList;

	// animation (use with ActionFactory.animate)
	
	/**
	 *  stores animation data
	 */
	public Animation animation;

	/**
	 * initialize default values of sprite properties
	 */
	public Sprite()
	{  
		this.position = new Vector();
		this.boundary = new Rectangle();

		// graphics (TODO: Verify completeness)
		this.visible = true;
		this.opacity  = 1.00;
		this.angle = 0;
		this.mirrored = false;
		this.flipped  = false;

		this.physics   = null;
		this.animation = null;
		
		// actions
		this.actionList = new ArrayList<Action>();
	}

	// basic methods
	/**
	 * Remove this sprite from the game.
	 * (In practice, this means removing all references to it,
	 *  so that it can be garbage collected.)
	 */
	public void remove()
	{
		this.visible = false;
		this.texture = null;
		this.physics = null;
		this.animation = null;
		this.actionList.clear();
		this.actionList = null;
	}

	/**
	 * Set the coordinates of the center of this sprite.
	 * @param x x-coordinate of center of sprite
	 * @param y y-coordinate of center of sprite
	 */
	public void setPosition(double x, double y)
	{
		this.position.setValues(x, y);
	}

	/**
	 * Move this sprite by the specified amounts.
	 * @param deltaX amount to move sprite along x direction
	 * @param deltaY amount to move sprite along y direction
	 */
	public void moveBy(double deltaX, double deltaY)
	{
		this.position.addValues(deltaX, deltaY);
	}   

	/**
	 * Set the texture to be displayed when rendering this sprite.
	 * Also sets default width and height of this sprite.
	 * @param tex texture to use for this sprite
	 */
	public void setTexture(Texture tex)
	{
		this.texture = tex;
		this.width   = tex.region.width;
		this.height  = tex.region.height;
	}

	/**
	 * Set size to use for both collision re and image drawing
	 * @param width width of sprite
	 * @param height height of sprite
	 */
	public void setSize(double width, double height)
	{
		this.width = width;
		this.height = height;
	}

	// collision methods

	/**
	 * Get boundary shape for this sprite, adjusted according to current position.
	 * Angle of rotation has no effect on the boundary.
	 * @return boundary shape for this sprite
	 */
	Rectangle getBoundary()
	{
		this.boundary.setValues(
			this.position.x - this.width/2, this.position.y - this.height/2, this.width, this.height);
		return this.boundary;
	}

	/**
	 * Check if this sprite's rectangle overlaps another sprite's.
	 * @param other sprite to check for overlap with
	 * @return true if this sprite overlaps other sprite
	 */
	public boolean isOverlapping(Sprite other)
	{
		return this.sat(other);
	}

	/**
	 * Check for overlap between this sprite and another using the separating axis theorem.
	 * https://programmerart.weebly.com/separating-axis-theorem.html
	 * @param other sprite to check for overlap with
	 * @return true if the rotated rectangles overlap
	 */
	public boolean sat(Sprite other)
	{
		return this.getSatTranslationVector(other) != null;
	}

	private Vector getSatTranslationVector(Sprite other)
	{
		double thisAngle = Math.toRadians(this.angle);
		double otherAngle = Math.toRadians(other.angle);
		double thisCos = Math.cos(thisAngle);
		double thisSin = Math.sin(thisAngle);
		double otherCos = Math.cos(otherAngle);
		double otherSin = Math.sin(otherAngle);
		double[] axesX = { thisCos, -thisSin, otherCos, -otherSin };
		double[] axesY = { thisSin, thisCos, otherSin, otherCos };
		double centerX = other.position.x - this.position.x;
		double centerY = other.position.y - this.position.y;
		double minimumOverlap = Double.POSITIVE_INFINITY;
		double minimumAxisX = 0;
		double minimumAxisY = 0;
		double minimumDirection = 0;

		for (int i = 0; i < axesX.length; i++)
		{
			double axisX = axesX[i];
			double axisY = axesY[i];
			double centerDistance = centerX * axisX + centerY * axisY;
			double thisRadius = Math.abs(axisX * thisCos + axisY * thisSin) * Math.abs(this.width) / 2
				+ Math.abs(-axisX * thisSin + axisY * thisCos) * Math.abs(this.height) / 2;
			double otherRadius = Math.abs(axisX * otherCos + axisY * otherSin) * Math.abs(other.width) / 2
				+ Math.abs(-axisX * otherSin + axisY * otherCos) * Math.abs(other.height) / 2;
			double overlap = thisRadius + otherRadius - Math.abs(centerDistance);

			if (overlap <= 0)
				return null;

			if (overlap < minimumOverlap)
			{
				minimumOverlap = overlap;
				minimumAxisX = axisX;
				minimumAxisY = axisY;
				minimumDirection = centerDistance >= 0 ? -1 : 1;
			}
		}

		return new Vector(
			minimumAxisX * minimumOverlap * minimumDirection,
			minimumAxisY * minimumOverlap * minimumDirection);
	}

	/**
	 * Prevent this sprite's rotated rectangle from overlapping another sprite's.
	 * @param other sprite to prevent overlap with
	 */
	public void preventOverlap(Sprite other)
	{
		Vector mtv = this.getSatTranslationVector(other);
		if (mtv != null)
		{
			this.moveBy(mtv.x, mtv.y);
		}
	}

	// angle methods

	// setAngle? use: toRadians?

	/**
	 * Rotate sprite by the specified angle.
	 * @param deltaAngle the angle (in degrees) to rotate this sprite
	 */
	public void rotateBy(double deltaAngle)
	{
		this.angle += deltaAngle;
	}

	/** 
	 * Move sprite by the specified distance at the specified angle.
	 * @param distance the distance to move this sprite
	 * @param angleDegrees the angle (in degrees) along which to move this sprite
	 */
	public void moveAtAngle(double distance, double angleDegrees)
	{
		this.position.addValues( distance * Math.cos(angleDegrees * Math.PI/180),
		                         distance * Math.sin(angleDegrees * Math.PI/180)  );
	}

	/**
	 * Move sprite forward by the specified distance at current angle.
	 * @param distance the distance to move this sprite
	 */
	public void moveForward(double distance)
	{
		this.moveAtAngle(distance, this.angle);
	}

/**
     * Render this sprite to a canvas using specified parameters
     */
	public void draw(Graphics2D context)
	{
		if ( !this.visible )
			return;

		Graphics2D spriteContext = (Graphics2D)context.create();
		try
		{
			Rectangle region = this.texture.region;
			spriteContext.translate(this.position.x, this.position.y);
			spriteContext.rotate(Math.toRadians(this.angle));
			spriteContext.scale(this.mirrored ? -1 : 1, this.flipped ? -1 : 1);
			spriteContext.clip(new Rectangle2D.Double(
				-this.width / 2, -this.height / 2, this.width, this.height));
			spriteContext.setComposite(java.awt.AlphaComposite.getInstance(
				java.awt.AlphaComposite.SRC_OVER, (float)this.opacity));

			AffineTransform imageTransform = new AffineTransform();
			imageTransform.translate(-this.width / 2, -this.height / 2);
			imageTransform.scale(this.width / region.width, this.height / region.height);
			imageTransform.translate(-region.left, -region.top);
			spriteContext.drawImage(this.texture.image, imageTransform, null);
		}
		finally
		{
			spriteContext.dispose();
		}
	}

	// screen methods

	/**
	 * Keep sprite completely within screen bounds 
	 * by adjusting position if necessary.
	 * @param screenWidth width of screen
	 * @param screenHeight height of screen
	 */
	public void boundToScreen(double screenWidth, double screenHeight)
	{
		if (this.position.x - this.width/2 < 0)
			this.position.x = this.width/2;
		if (this.position.x + this.width/2 > screenWidth)
			this.position.x = screenWidth - this.width/2;
		if (this.position.y - this.height/2 < 0)
			this.position.y = this.height/2;
		if (this.position.y + this.height/2 > screenHeight)
			this.position.y = screenHeight - this.height/2;
	}

	/**
	 * If sprite moves completely beyond one edge of the screen,
	 * adjust position so that it reappears by opposite edge of the screen.
	 * @param screenWidth width of screen
	 * @param screenHeight height of screen
	 */
	public void wrapToScreen(double screenWidth, double screenHeight)
	{
		if (this.position.x + this.width/2 < 0)
			this.position.x = screenWidth + this.width/2;
		if (this.position.x - this.width/2 > screenWidth)
			this.position.x = -this.width/2; 
		if (this.position.y + this.height/2 < 0)
			this.position.y = screenHeight + this.height/2;
		if (this.position.y - this.height/2 > screenHeight)
			this.position.y = -this.height/2;
	}

	/**
	 * Check if sprite (boundary rectangle) remains on screen
	 * @param screenWidth width of screen
	 * @param screenHeight height of screen
	 * @return true, if part of sprite (boundary rectangle) remains on screen
	 */
	public boolean isOnScreen(double screenWidth, double screenHeight)
	{
		boolean offScreen = (this.position.x + this.width/2 < 0)
				|| (this.position.x - this.width/2 > screenWidth)
				|| (this.position.y + this.height/2 < 0)
				|| (this.position.y - this.height/2 > screenHeight);

		return (!offScreen);
	}

	// physics
	
	/**
     * Initialize physics object and corresponding values.
     * @param accValue acceleration value
     * @param maxSpeed maximum speed
     * @param decValue deceleration value
     */
	public void setPhysics(double accValue, double maxSpeed, double decValue)
	{
		this.physics = new Physics(accValue, maxSpeed, decValue);
	}

	/**
	 * Simulate this sprite bouncing off other sprite.
	 * Requires {@link #physics} object to be initialized.
	 * @param other Sprite acting as solid surface to bounce against
	 */
	public void bounceAgainst(Sprite other)
	{
		Vector mtv = this.getSatTranslationVector(other);
		if (mtv != null)
		{
			// prevent overlap
			this.moveBy(mtv.x, mtv.y);

			// assume surface perpendicular to displacement
			double surfaceAngle = mtv.getAngle() + 90; 
			// adjust velocity
			this.physics.bounceAgainst(surfaceAngle);
		}
	}

	// animation

	/**
	 * Set the animation to be used by this Sprite.
	 * Also sets texture, width, and height.
	 * @param anim Animation to be used by this Sprite
	 */
	public void setAnimation(Animation anim)
	{
		this.animation = anim;
		this.texture   = anim.currentTexture;
		this.width     = anim.currentTexture.region.width;
		this.height    = anim.currentTexture.region.height;
	}
	
	// actions

	/**
	 * Add an {@link Action} to this Sprite. Actions are automatically run.
	 * @param a action to add to this sprite
	 */
	public void addAction(Action a)
	{
		actionList.add(a);
	}

	/**
	 *  Run any {@link Action} objects added to this Sprite.
	 *  Actions are run in parallel (except for those created with {@link ActionFactory#sequence(Action...)}
	 *   and removed from the Sprite when they are finished.
	 *  @param deltaTime amount of time that has passed since the last iteration of the game loop
	 */

	public void act(double deltaTime)
	{
		// update physics, position (based on velocity and acceleration)
		//   if it has been initialized for this sprite
		if ( this.physics != null )
		{
			// update position
			this.physics.positionVector.x = this.position.x;
			this.physics.positionVector.y = this.position.y;

			this.physics.update(deltaTime);

			this.position.x = this.physics.positionVector.x;
			this.position.y = this.physics.positionVector.y;
		}
		
		// update animation, current texture
		//   if it has been initialized for this sprite
		if ( this.animation != null )
		{
			this.animation.update(deltaTime);
			this.texture = this.animation.currentTexture;
		}
		
		// update all actions (in parallel, by default)
		ArrayList<Action> actionListCopy = new ArrayList<Action>(this.actionList);
		for (Action a : actionListCopy)
		{
			boolean finished = a.apply(this, deltaTime);
			if (finished)
				this.actionList.remove(a);
		}
	}

}

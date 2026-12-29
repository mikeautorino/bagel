package bagel;

import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

/**
 * Image data used when drawing a {@link Sprite}.
 * Multiple instances of a {@link Sprite} may share a single Texture reference.
 */
public class Texture
{
	/**
	 *  The image to be drawn.
	 */
	public BufferedImage image;
	
	/**
	 *  A rectangular sub-area of the image to be drawn.
	 *  Used for spritesheet animation.
	 */
	public Rectangle region;

	/**
	 *  Create an empty texture. Useful when reusing a previously loaded image;
	 *  used by {@link Animation} and {@link TileMap}.
	 */
	public static Texture load(String imageFileName)
    {
		try 
		{
			Texture tex = new Texture();
			tex.image   = ImageIO.read(new File(imageFileName));
			tex.region  = new Rectangle();
			tex.region.setValues( 0, 0, tex.image.getWidth(), tex.image.getHeight() );
			return tex;
        } 
		catch (IOException e) 
		{
			System.err.println("error reading file");
            e.printStackTrace();
			return null;
        }
	}
}

package bagel;

import java.io.File;
import javax.sound.sampled.*;

/**
 *  Load an audio file (sound or music).
 *
 *  Sound files are typically small, short audio files 
 *  that are played when discrete game events occur 
 *  (such as when an item is collected, or when two objects collide).
 *  Sound files are completely loaded into memory.
 *  A small pool of clips allows short sounds to overlap.
 *
 *  Music files are typically large, long audio files
 *  containing background music that is played continuously during the game.
 *  Music files are streamed from a file as they are played.
 */
public class Audio
{
	private static final int CLIP_COUNT = 4;

	private Clip[] clips = new Clip[CLIP_COUNT];
	private int nextClipIndex;
	private volatile boolean looping;
	private volatile float volume;
	private File musicFile;
	private AudioFormat musicOutputFormat;
	private volatile SourceDataLine musicLine;
	private volatile Thread musicThread;
	private volatile boolean stopMusicRequested;

	/**
	 *  Constructor for internal methods;
	 *  use {@link #loadMusic(String)} or {@link #loadSound(String)} to create an instance.
	 */
	Audio()
	{
		this.volume = 1.0f;
	}
	
	/**
	 * Create an audio object from a sound file.
	 * @param fileName name of the sound file
	 * @return an Audio object
	 */
	public static Audio loadSound(String fileName)
	{
		Audio audio = new Audio();
		try
		{
			File audioFile = new File(fileName);
			for (int i = 0; i < audio.clips.length; i++)
			{
				Clip clip = AudioSystem.getClip();
				try (AudioInputStream audioStream = AudioSystem.getAudioInputStream(audioFile))
				{
					clip.open(audioStream);
				}
				catch (Exception e)
				{
					clip.close();
					throw e;
				}
				audio.clips[i] = clip;
			}
		}
		catch (Exception e)
		{
			audio.closeClips();
			System.err.println("Error loading sound file: " + fileName);
			e.printStackTrace();
		}
		return audio;
	}

	/**
	 * Create an audio object that streams a music file during playback.
	 * @param fileName name of the music file
	 * @return an Audio object
	 */
	public static Audio loadMusic(String fileName)
	{
		Audio audio = new Audio();
		try
		{
			File musicFile = new File(fileName);
			try (AudioInputStream stream = AudioSystem.getAudioInputStream(musicFile))
			{
				audio.musicOutputFormat = getMusicOutputFormat(stream.getFormat());
			}
			audio.musicFile = musicFile;
		}
		catch (Exception e)
		{
			System.err.println("Error loading music file: " + fileName);
			e.printStackTrace();
		}
		return audio;
	}

	private static AudioFormat getMusicOutputFormat(AudioFormat sourceFormat)
	{
		if (AudioFormat.Encoding.PCM_SIGNED.equals(sourceFormat.getEncoding())
			&& sourceFormat.getSampleSizeInBits() == 16
			&& !sourceFormat.isBigEndian())
		{
			return sourceFormat;
		}

		AudioFormat outputFormat = new AudioFormat(
			AudioFormat.Encoding.PCM_SIGNED,
			sourceFormat.getSampleRate(),
			16,
			sourceFormat.getChannels(),
			sourceFormat.getChannels() * 2,
			sourceFormat.getSampleRate(),
			false);
		if (!AudioSystem.isConversionSupported(outputFormat, sourceFormat))
			throw new IllegalArgumentException("Unsupported music format: " + sourceFormat);

		return outputFormat;
	}

	private void closeClips()
	{
		for (int i = 0; i < this.clips.length; i++)
		{
			Clip clip = this.clips[i];
			if (clip != null)
			{
				clip.close();
				this.clips[i] = null;
			}
		}
	}
	
	/**
	 * Set whether this audio should repeat forever or play once.
	 * @param loop whether this audio should repeat forever
	 */
	public void setLoop(boolean loop)
	{
		this.looping = loop;
		if (this.musicFile != null)
			return;

		Clip clip = this.clips[0];
		if (clip != null)
		{
			if (loop)
				clip.loop(Clip.LOOP_CONTINUOUSLY);
			else
				clip.loop(0);
		}
	}
	
	/**
	 * Set volume of audio playback. 
	 * @param volume value between 0.0 (silent) and 1.0 (original volume).
	 */
	public void setVolume(double volume)
	{
		this.volume = (float) Math.max(0.0, Math.min(1.0, volume));

		if (this.musicFile != null)
		{
			if (this.musicLine != null)
				this.applyVolume(this.musicLine);
			return;
		}
		
		for (Clip clip : this.clips)
		{
			if (clip != null)
				this.applyVolume(clip);
		}
	}

	private void applyVolume(Line line)
	{
		if (!line.isControlSupported(FloatControl.Type.MASTER_GAIN))
		{
			if (this.volume != 1.0f)
				throw new IllegalStateException("Audio line does not support volume control");
			return;
		}

		FloatControl volumeControl = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
		float gain = this.volume == 0.0f
			? volumeControl.getMinimum()
			: (float) (20.0 * Math.log10(this.volume));
		gain = Math.max(volumeControl.getMinimum(), Math.min(volumeControl.getMaximum(), gain));
		volumeControl.setValue(gain);
	}
	
	/**
	 *  Play the loaded audio file.
	 */
	public void play()
	{
		if (this.musicFile != null)
		{
			this.playMusic();
			return;
		}

		Clip clip = this.looping ? this.clips[0] : this.nextClip();
		if (clip != null)
		{
			clip.setFramePosition(0);
			clip.start();
		}
	}

	private void playMusic()
	{
		synchronized (this)
		{
			if (this.musicThread != null && this.musicThread.isAlive())
				return;

			this.stopMusicRequested = false;
			this.musicThread = new Thread(this::streamMusic, "Audio-Music");
			this.musicThread.setDaemon(true);
			this.musicThread.start();
		}
	}

	private void streamMusic()
	{
		SourceDataLine line = null;
		try
		{
			line = AudioSystem.getSourceDataLine(this.musicOutputFormat);
			line.open(this.musicOutputFormat);
			this.musicLine = line;
			this.applyVolume(line);

			int frameSize = this.musicOutputFormat.getFrameSize();
			int bufferSize = Math.max(frameSize, 4096 - 4096 % frameSize);
			byte[] buffer = new byte[bufferSize];

			do
			{
				try (AudioInputStream sourceStream = AudioSystem.getAudioInputStream(this.musicFile);
					 AudioInputStream stream = this.toMusicOutputFormat(sourceStream))
				{
					line.start();
					int bytesRead;
					while (!this.stopMusicRequested
						&& (bytesRead = stream.read(buffer, 0, buffer.length)) != -1)
					{
						int offset = 0;
						while (offset < bytesRead && !this.stopMusicRequested)
						{
							int bytesWritten = line.write(buffer, offset, bytesRead - offset);
							if (bytesWritten == 0)
								break;
							offset += bytesWritten;
						}
					}
				}
			}
			while (this.looping && !this.stopMusicRequested);

			if (this.stopMusicRequested)
				line.flush();
			else
				line.drain();
		}
		catch (Exception e)
		{
			if (!this.stopMusicRequested)
			{
				System.err.println("Error playing music file: " + this.musicFile);
				e.printStackTrace();
			}
		}
		finally
		{
			if (line != null)
			{
				line.stop();
				line.close();
			}
			this.musicLine = null;
			this.musicThread = null;
		}
	}

	private AudioInputStream toMusicOutputFormat(AudioInputStream stream)
	{
		if (this.musicOutputFormat.matches(stream.getFormat()))
			return stream;
		return AudioSystem.getAudioInputStream(this.musicOutputFormat, stream);
	}

	private Clip nextClip()
	{
		for (int offset = 0; offset < this.clips.length; offset++)
		{
			int index = (this.nextClipIndex + offset) % this.clips.length;
			Clip clip = this.clips[index];
			if (clip != null && !clip.isActive())
			{
				this.nextClipIndex = (index + 1) % this.clips.length;
				return clip;
			}
		}

		Clip clip = this.clips[this.nextClipIndex];
		this.nextClipIndex = (this.nextClipIndex + 1) % this.clips.length;
		return clip;
	}

	/**
	 * Check if the audio clip is currently playing
	 * 
	 */
	public boolean isPlaying() {
		if (this.musicFile != null)
			return this.musicThread != null && this.musicThread.isAlive();

		for (Clip clip : this.clips)
		{
			if (clip != null && clip.isActive())
				return true;
		}
		return false;
	}
	
	/**
	 * Stop the audio from currently playing.
	 */
	public void stop()
	{
		if (this.musicFile != null)
		{
			this.stopMusicRequested = true;
			SourceDataLine line = this.musicLine;
			if (line != null)
			{
				line.stop();
				line.flush();
			}
			return;
		}

		for (Clip clip : this.clips)
		{
			if (clip != null)
				clip.stop();
		}
	}

	/**
	 * Waits until playback completes
	 */
	public void drain()
	{
		if (this.musicFile != null)
		{
			Thread thread = this.musicThread;
			if (thread != null && thread != Thread.currentThread())
			{
				try
				{
					thread.join();
				}
				catch (InterruptedException e)
				{
					Thread.currentThread().interrupt();
				}
			}
			return;
		}

		for (Clip clip : this.clips)
		{
			if (clip != null)
				clip.drain();
		}
	}
}

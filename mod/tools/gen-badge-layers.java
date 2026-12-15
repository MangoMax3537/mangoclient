// Derives the two layers of the tintable rank mango from the hand-painted
// badge bitmaps in assets/mangoconfig/textures/font/:
//
//   mango_body.png  the member mango (mango_grey.png) as pure greyscale, its
//                   interior lifted towards white so a text colour multiplies
//                   to roughly that colour; the dark outline stays dark. The
//                   leaf pixels are cut out.
//   mango_leaf.png  only the green leaf of mango_plus.png, in its own colours,
//                   plus the two or three white highlight pixels of the body,
//                   transparent everywhere else.
//
// Run (JDK 11+, no dependencies):  java mod/tools/gen-badge-layers.java <font dir>
// It prints the advance of each glyph as Minecraft computes it, so the space
// entries in mango.json can be checked.
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

public class GenBadgeLayers {
	public static void main(String[] args) throws Exception {
		File dir = new File(args.length > 0 ? args[0] : ".");
		BufferedImage grey = ImageIO.read(new File(dir, "mango_grey.png"));
		BufferedImage plus = ImageIO.read(new File(dir, "mango_plus.png"));
		int w = grey.getWidth(), h = grey.getHeight();
		BufferedImage body = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		BufferedImage leaf = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);

		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int g = grey.getRGB(x, y), p = plus.getRGB(x, y);
				int ga = g >>> 24, pa = p >>> 24;
				int pr = p >> 16 & 255, pg = p >> 8 & 255, pb = p & 255;
				// The leaf: the upper-left pixels of the Mango+ logo that are green.
				boolean isLeaf = pa != 0 && x < 6 && y < 8 && pg > pr && pg > pb;
				// The shine: near-white pixels of the Mango+ body.
				boolean isShine = pa != 0 && pr >= 0xf0 && pg >= 0xf0 && pb >= 0x90;

				if (isLeaf) leaf.setRGB(x, y, p);
				else if (isShine) leaf.setRGB(x, y, g);

				if (ga == 0 || isLeaf) continue;
				int luma = (int) Math.round(0.299 * (g >> 16 & 255) + 0.587 * (g >> 8 & 255) + 0.114 * (g & 255));
				// Outline (<= 0x60) unchanged; the body above it lifted on a square-root
				// curve so 0xee becomes white and the shading keeps its gradient
				// (middle tone ~0xc6 -> ~0xe7, lower left ~0xa0 -> ~0xc6).
				double t = Math.min(1.0, Math.max(0.0, (luma - 0x60) / (double) (0xee - 0x60)));
				int v = luma <= 0x60 ? luma : (int) Math.round(0x60 + 0x9f * Math.sqrt(t));
				body.setRGB(x, y, ga << 24 | v << 16 | v << 8 | v);
			}
		}
		ImageIO.write(body, "png", new File(dir, "mango_body.png"));
		ImageIO.write(leaf, "png", new File(dir, "mango_leaf.png"));
		// mango.json draws the 16 px cells at height 8: scale 0.5.
		System.out.println("advance body=" + advance(body, 0.5f) + " leaf=" + advance(leaf, 0.5f)
			+ " member=" + advance(grey, 0.5f));
	}

	/** Minecraft's BitmapProvider: (int) (0.5 + actualWidth * scale) + 1. */
	static int advance(BufferedImage img, float scale) {
		int width = 0;
		for (int x = img.getWidth() - 1; x >= 0 && width == 0; x--)
			for (int y = 0; y < img.getHeight(); y++)
				if (img.getRGB(x, y) >>> 24 != 0) { width = x + 1; break; }
		return (int) (0.5 + width * scale) + 1;
	}
}

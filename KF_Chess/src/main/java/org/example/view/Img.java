package org.example.view;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;

public class Img {

    private BufferedImage img;

    public Img read(String path,
                    Dimension targetSize,
                    boolean keepAspect,
                    Object interpolation) {

        try {
            java.net.URL url = ResourceLocator.find(path);
            if (url == null) throw new IllegalArgumentException("Image not found: " + path);
            img = ImageIO.read(url);
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot load image: " + path);
        }
        if (img == null) throw new IllegalArgumentException("Unsupported image: " + path);

        if (targetSize != null) {
            int tw = targetSize.width, th = targetSize.height;
            int w = img.getWidth(), h = img.getHeight();

            int nw, nh;
            if (keepAspect) {
                double s = Math.min(tw / (double) w, th / (double) h);
                nw = (int) Math.round(w * s);
                nh = (int) Math.round(h * s);
            } else { nw = tw; nh = th; }

            BufferedImage dst = new BufferedImage(
                    nw, nh,
                    img.getColorModel().hasAlpha()
                            ? BufferedImage.TYPE_INT_ARGB
                            : BufferedImage.TYPE_INT_RGB);

            Graphics2D g = dst.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                               RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(img, 0, 0, nw, nh, null);
            g.dispose();
            img = dst;
        }
        return this;
    }

    public Img read(String path) { return read(path, null, false, null); }

    public void drawOn(Img other, int x, int y) {
        if (img == null || other.img == null)
            throw new IllegalStateException("Both images must be loaded.");

        if (x + img.getWidth()  > other.img.getWidth()
         || y + img.getHeight() > other.img.getHeight())
            throw new IllegalArgumentException("Patch exceeds destination bounds.");

        Graphics2D g = other.img.createGraphics();
        g.setComposite(AlphaComposite.SrcOver);
        g.drawImage(img, x, y, null);
        g.dispose();
    }

    public void putText(String txt, int x, int y, float fontSize,
                        Color color, int thickness) {

        if (img == null) throw new IllegalStateException("Image not loaded.");

        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                           RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(color);
        g.setFont(img.getGraphics().getFont().deriveFont(fontSize * 12));
        g.drawString(txt, x, y);
        g.dispose();
    }

    public void show() {
        if (img == null) throw new IllegalStateException("Image not loaded.");

        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Image");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.add(new JLabel(new ImageIcon(img)));
            f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }

    public BufferedImage get() { return img; }

    public Img createEmpty(int width, int height, boolean withAlpha) {
        img = new BufferedImage(width, height, withAlpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        if (withAlpha) {
            g.setComposite(AlphaComposite.Clear);
            g.fillRect(0,0,width,height);
            g.setComposite(AlphaComposite.SrcOver);
        } else {
            g.setColor(Color.BLACK);
            g.fillRect(0,0,width,height);
        }
        g.dispose();
        return this;
    }

    public void drawRect(int x, int y, int width, int height, Color color) {
        float thickness = 2.0f;
        if (this.img == null) {
            throw new IllegalStateException("Image not loaded.");
        }

        Graphics2D graphics = this.img.createGraphics();
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(thickness));
        graphics.drawRect(x, y, width, height);
        graphics.dispose();
    }

    public void fillRect(int x, int y, int width, int height, Color color) {
        if (this.img == null) {
            throw new IllegalStateException("Image not loaded.");
        }

        Graphics2D graphics = this.img.createGraphics();
        graphics.setColor(color);
        graphics.fillRect(x, y, width, height);
        graphics.dispose();
    }

    public Img resize(int width, int height) {
        if (this.img == null) {
            throw new IllegalStateException("Image not loaded.");
        }
        if (this.img.getWidth() == width && this.img.getHeight() == height) {
            return this;
        }

        BufferedImage dst = new BufferedImage(
                width, height,
                this.img.getColorModel().hasAlpha()
                        ? BufferedImage.TYPE_INT_ARGB
                        : BufferedImage.TYPE_INT_RGB);

        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(this.img, 0, 0, width, height, null);
        g.dispose();

        Img result = new Img();
        result.img = dst;
        return result;
    }

    public Img copy() {
        if (this.img == null) {
            throw new IllegalStateException("Image not loaded.");
        }

        BufferedImage copy = new BufferedImage(
                this.img.getWidth(),
                this.img.getHeight(),
                BufferedImage.TYPE_INT_ARGB
        );

        Graphics2D graphics = copy.createGraphics();
        graphics.drawImage(this.img, 0, 0, null);
        graphics.dispose();

        Img result = new Img();
        result.img = copy;
        return result;
    }

    public void drawLine(int x1, int y1, int x2, int y2, Color color) {
        if (this.img == null) {
            throw new IllegalStateException("Image not loaded.");
        }

        Graphics2D graphics = this.img.createGraphics();
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(1.0f));
        graphics.drawLine(x1, y1, x2, y2);
        graphics.dispose();
    }

}

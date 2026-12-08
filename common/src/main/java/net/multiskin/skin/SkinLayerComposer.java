package net.multiskin.skin;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.multiskin.skin.screen.SkinLibrary;

public final class SkinLayerComposer {
    private SkinLayerComposer() {
    }

    public static BufferedImage compose(String baseSource, List<SkinLibrary.SkinEntry> layers)
            throws IOException, InterruptedException {
        BufferedImage base = SkinImageSource.load(baseSource);
        if (layers.isEmpty()) {
            return base;
        }

        List<BufferedImage> overlays = new ArrayList<>(layers.size());
        int size = base.getWidth();
        for (SkinLibrary.SkinEntry layer : layers) {
            BufferedImage overlay = SkinImageSource.load(layer.url());
            overlays.add(overlay);
            size = Math.max(size, overlay.getWidth());
        }

        BufferedImage composed = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = composed.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            graphics.setComposite(AlphaComposite.Src);
            graphics.drawImage(base, 0, 0, size, size, null);
            graphics.setComposite(AlphaComposite.SrcOver);
            for (BufferedImage overlay : overlays) {
                graphics.drawImage(overlay, 0, 0, size, size, null);
            }
        } finally {
            graphics.dispose();
        }
        return SkinManager.validateSkinImage(composed);
    }
}

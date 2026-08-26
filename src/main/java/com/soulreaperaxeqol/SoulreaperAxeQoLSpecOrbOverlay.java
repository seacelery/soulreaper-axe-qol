package com.soulreaperaxeqol;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import javax.imageio.ImageIO;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.widgets.Widget;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

import java.awt.image.BufferedImage;
import java.util.Objects;

import static com.soulreaperaxeqol.SoulreaperAxeQoLConstants.NATIVE_SPEC_ORB_DISABLED_COLOR;
import static com.soulreaperaxeqol.SoulreaperAxeQoLConstants.getOrbTextColor;

/**
 * Repaints the native special attack orb with a normal spec-energy fill and the
 * default spec icon while the Soulreaper Axe is equipped, for players who don't
 * want the axe's stack count shown on the orb at all. Spec regen ring is left to
 * RuneLite's own regen meter plugin.
 */
@Slf4j
public class SoulreaperAxeQoLSpecOrbOverlay extends Overlay {
    // Matches RuneLite core's RegenMeterOverlay anchor (OFFSET=27, DIAMETER=26) exactly,
    // so this orb stays concentric with the regen ring it now relies on instead of drawing its own.
    private static final int REGEN_METER_OFFSET_X = 27;

    private static final double INNER_CIRCLE_DIAMETER = 26D;

    private static final double ANCHOR_OFFSET_X = REGEN_METER_OFFSET_X + INNER_CIRCLE_DIAMETER / 2.0;

    private static final int TEXT_OFFSET_Y = 2;

    private static final Color OUTER_ORB_COLOR = new Color(0x151515);

    private final Client client;
    private final SoulreaperAxeQoLPlugin plugin;
    private final SoulreaperAxeQoLConfig config;

    private BufferedImage specOrbImage;
    private BufferedImage specOrbActivatedImage;
    private BufferedImage specialAttackSprite;

    private boolean imagesLoaded = false;

    private final Font osrsFont;

    private Widget getSpecOrbWidget()
    {
        Widget widget = client.getWidget(InterfaceID.Orbs.ORB_SPECENERGY);

        if (widget == null || widget.isHidden())
        {
            widget = client.getWidget(InterfaceID.OrbsNomap.ORB_SPECENERGY);
        }

        return widget != null && !widget.isHidden() ? widget : null;
    }

    /**
     * Resolved from the orb graphic's own hidden state (which we never touch) rather than the
     * text widget's own, since we hide the text widget ourselves and still need to find it again
     * on later frames.
     */
    private Widget getSpecEnergyTextWidget()
    {
        Widget resizableOrb = client.getWidget(InterfaceID.Orbs.ORB_SPECENERGY);
        boolean resizable = resizableOrb != null && !resizableOrb.isHidden();

        return client.getWidget(resizable ? InterfaceID.Orbs.SPECENERGY_TEXT : InterfaceID.OrbsNomap.SPECENERGY_TEXT);
    }

    public void refreshOrbImages()
    {
        imagesLoaded = false;
        specOrbImage = null;
        specOrbActivatedImage = null;
    }

    public BufferedImage recolorImage(BufferedImage image, Color newColor) {
        float[] newHSBValues = Color.RGBtoHSB(newColor.getRed(), newColor.getGreen(), newColor.getBlue(), null);
        float brightnessMultiplier = newHSBValues[2];

        BufferedImage recoloredImage = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);

        for (int i = 0; i < image.getWidth(); i++) {
            for (int j = 0; j < image.getHeight(); j++) {
                int rgba = image.getRGB(i, j);

                Color originalColor = new Color(rgba, true);

                float[] originalHSBValues = Color.RGBtoHSB(originalColor.getRed(), originalColor.getGreen(), originalColor.getBlue(), null);
                double brightness = Math.min(originalHSBValues[2] * brightnessMultiplier * 1.5, 1.0);
                int alpha = originalColor.getAlpha();

                int newRgba = Color.HSBtoRGB(newHSBValues[0], newHSBValues[1], (float) brightness);
                newRgba = (alpha << 24) | (newRgba & 0x00FFFFFF);

                recoloredImage.setRGB(i, j, newRgba);
            }
        }
        return recoloredImage;
    }

    @Inject
    public SoulreaperAxeQoLSpecOrbOverlay(Client client, SoulreaperAxeQoLPlugin plugin, SoulreaperAxeQoLConfig config, ConfigManager configManager) {
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);

        this.client = client;
        this.plugin = plugin;
        this.config = config;

        this.osrsFont = FontManager.getRunescapeSmallFont();

        try {
            specialAttackSprite = ImageIO.read(Objects.requireNonNull(getClass().getResourceAsStream("/special_attack_sprite.png")));
        } catch (Exception error) {
            log.debug("Failed to load sprite", error);
        }
    }

    @Override
    public Dimension render(Graphics2D g) {
        if (!plugin.isSoulreaperAxeEquipped() || !config.hideAxeStackOrb()) {
            // Not our mode right now (axe unequipped, a different weapon equipped, or the
            // toggle is off) - make sure the native text widget isn't left hidden from a
            // previous frame where it was.
            restoreSpecEnergyText();
            return null;
        }

        loadSpecOrbImage();
        renderSpecOrb(g);
        renderSpecEnergyText(g);

        return null;
    }

    private void loadSpecOrbImage() {
        if (imagesLoaded && specOrbImage != null) return;

        try {
            BufferedImage baseOrbImage = ImageIO.read(Objects.requireNonNull(getClass().getResourceAsStream("/spec_orb_image.png")));
            BufferedImage baseOrbActivatedImage = ImageIO.read(Objects.requireNonNull(getClass().getResourceAsStream("/spec_orb_activated_image.png")));

            Color orbColor = config.useNativeGreyOrb() ? NATIVE_SPEC_ORB_DISABLED_COLOR : config.getSpecOrbColor();

            specOrbImage = recolorImage(baseOrbImage, orbColor);
            specOrbActivatedImage = recolorImage(baseOrbActivatedImage, orbColor);

            imagesLoaded = true;
        } catch (Exception error) {
            log.debug("Failed to load or recolour image", error);
        }
    }

    private void renderSpecOrb(Graphics2D g)
    {
        BufferedImage image = plugin.isSpecialAttackEnabled() ? specOrbActivatedImage : specOrbImage;

        Widget widget = getSpecOrbWidget();
        if (widget == null || image == null) {
            return;
        }

        Rectangle bounds = widget.getBounds();

        double centerX = bounds.x + ANCHOR_OFFSET_X;
        double centerY = bounds.y + bounds.height / 2.0;

        g.setColor(OUTER_ORB_COLOR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.fill(new Arc2D.Double(
                centerX - INNER_CIRCLE_DIAMETER / 2,
                centerY - INNER_CIRCLE_DIAMETER / 2,
                INNER_CIRCLE_DIAMETER,
                INNER_CIRCLE_DIAMETER,
                90,
                360,
                Arc2D.PIE
        ));

        double fillPercent = plugin.getSpecialAttackPercent() / 100.0;

        int imageX = (int) Math.round(centerX - image.getWidth() / 2.0);
        int imageY = (int) Math.round(centerY - image.getHeight() / 2.0);

        Shape prevClip = g.getClip();

        try
        {
            int visibleHeight = (int) Math.round(image.getHeight() * fillPercent);
            int clipY = imageY + image.getHeight() - visibleHeight;

            g.setClip(
                    imageX,
                    clipY,
                    image.getWidth(),
                    visibleHeight
            );

            g.drawImage(image, imageX, imageY, null);
        }
        finally
        {
            g.setClip(prevClip);
        }

        renderOrbIcon(g, specialAttackSprite);
    }

    private void renderOrbIcon(Graphics2D g, BufferedImage image)
    {
        Widget widget = getSpecOrbWidget();
        if (widget == null || image == null) {
            return;
        }

        Rectangle bounds = widget.getBounds();

        int centerX = (int) Math.round(bounds.x + ANCHOR_OFFSET_X);
        int centerY = (int) Math.round(bounds.y + bounds.height / 2.0);

        int x = centerX - image.getWidth() / 2;
        int y = centerY - image.getHeight() / 2;

        g.drawImage(image, x, y, null);
    }

    public void restoreSpecEnergyText()
    {
        Widget widget = getSpecEnergyTextWidget();
        if (widget != null) {
            widget.setHidden(false);
        }
    }

    /**
     * The native client keeps rewriting this widget's text to the axe's stack count on its own
     * schedule (varbit changes, script ticks), so fighting over the value with setText() always
     * loses for a frame here and there. Instead we just hide the native widget every frame and
     * draw our own number - same "paint over it" approach the axe-stack orb graphic itself uses,
     * relying on this overlay's ABOVE_WIDGETS layer to guarantee it draws after the (hidden)
     * native widget every frame, with nothing left to race.
     */
    private void renderSpecEnergyText(Graphics2D g)
    {
        Widget widget = getSpecEnergyTextWidget();
        if (widget == null) {
            return;
        }

        widget.setHidden(true);

        Rectangle bounds = widget.getBounds();
        String text = String.valueOf(plugin.getSpecialAttackPercent());

        g.setFont(osrsFont);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int textWidth = g.getFontMetrics().stringWidth(text);
        int textHeight = g.getFontMetrics().getHeight();
        int centerX = bounds.x + bounds.width / 2;
        int centerY = bounds.y + bounds.height / 2 + TEXT_OFFSET_Y;

        g.setColor(Color.BLACK);
        g.drawString(text, centerX - textWidth / 2 + 1, centerY + textHeight / 4 + 1);

        g.setColor(getOrbTextColor(plugin.getSpecialAttackPercent(), 100));
        g.drawString(text, centerX - textWidth / 2, centerY + textHeight / 4);
    }
}

package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.api.v1.Style;
import com.mahghuuuls.justsomebars.core.StyleBook;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/** Own the small validated textures so a broken replacement cannot poison the global texture cache. */
final class StyleTextures {
    final TextureResolver<DynamicTexture> resolver;

    StyleTextures(StyleBook book, IResourceManager manager) {
        resolver = new TextureResolver<>(book, style -> load(manager, style));
    }

    StyleBook preferences() {
        return com.mahghuuuls.justsomebars.client.ClientSetup.currentLayout().styles;
    }

    static ResourceLocation location(String texture) {
        // The single-argument constructor drops one-character namespaces in Minecraft 1.12.2.
        int colon = texture.indexOf(':');
        return new ResourceLocation(texture.substring(0, colon), texture.substring(colon + 1));
    }

    private static DynamicTexture load(IResourceManager manager, Style style) {
        // A diagnostic lookup may load an image outside the normal guarded drawing pass.
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try (IResource resource = manager.getResource(location(style.texture))) {
            return new DynamicTexture(decode(resource.getInputStream(), style.kind));
        } catch (IOException | RuntimeException ex) {
            LogManager.getLogger("justsomebars").warn("Unavailable {} texture for {}, using fallback", style.kind, style.id);
            return null;
        } finally {
            GlStateManager.bindTexture(bound);
        }
    }

    static BufferedImage decode(InputStream stream, Style.Kind kind) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("png").next();
        try (MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(stream)) {
            reader.setInput(input, true, true);
            if (reader.getWidth(0) != kind.width || reader.getHeight(0) != kind.height) {
                throw new IOException("Unexpected HUD texture dimensions");
            }
            return reader.read(0);
        } finally {
            reader.dispose();
        }
    }

    void release() { resolver.clear(DynamicTexture::deleteGlTexture); }
}

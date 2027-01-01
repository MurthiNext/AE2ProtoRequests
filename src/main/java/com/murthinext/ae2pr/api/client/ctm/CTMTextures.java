package com.murthinext.ae2pr.api.client.ctm;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * 连接纹理的图集登记表：基础贴图 {@code block/...} 对应图集 {@code ctm/..._ctm}。
 *
 * <p>两种连接方式都只需登记一张底图：
 * <ul>
 *     <li>{@link #registerTile47}：8×8 47-tile 图集，按边与角状态选单块（{@link Tile47CTMMeshBuilder}）</li>
 *     <li>{@link #registerQuadrant}：4×4 象限图集，一个面拆四象限取块（{@link QuadrantCTMMeshBuilder}）</li>
 *     <li>{@link #registerSprite}：仅登记底图用于换装取图，不参与连接</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class CTMTextures {

    private static final String ATLAS_SUFFIX = "_ctm";

    private static final String BLOCK_PREFIX = "block/";

    private record Snapshot(
            Map<ResourceLocation, TextureAtlasSprite> bases,
            Map<ResourceLocation, TextureAtlasSprite> atlases,
            Map<ResourceLocation, CTMLayout> layoutsBySprite) {

        private static final Snapshot EMPTY = new Snapshot(Map.of(), Map.of(), Map.of());
    }

    // 底图 → 图集布局
    private static final Map<ResourceLocation, CTMLayout> LAYOUTS = new LinkedHashMap<>();
    private static volatile Snapshot snapshot = Snapshot.EMPTY;

    private CTMTextures() {}

    // 登记 47-tile 连接底图，重复登记以先登记者为准
    public static void registerTile47(String basePath) {
        registerTile47(Ids.of(basePath));
    }

    public static synchronized void registerTile47(ResourceLocation base) {
        LAYOUTS.putIfAbsent(base, CTMLayout.TILE_47);
    }

    // 登记四象限连接底图
    public static void registerQuadrant(String basePath) {
        registerQuadrant(Ids.of(basePath));
    }

    public static synchronized void registerQuadrant(ResourceLocation base) {
        LAYOUTS.putIfAbsent(base, CTMLayout.QUADRANT);
    }

    // 只登记底图，供换装时取用，不参与连接
    public static void registerSprite(String basePath) {
        registerSprite(Ids.of(basePath));
    }

    public static synchronized void registerSprite(ResourceLocation base) {
        LAYOUTS.putIfAbsent(base, CTMLayout.SPRITE_ONLY);
    }

    public static ResourceLocation atlasId(ResourceLocation base) {
        String path = base.getPath();
        if (path.startsWith(BLOCK_PREFIX)) {
            path = path.substring(BLOCK_PREFIX.length());
        }
        return ResourceLocation.fromNamespaceAndPath(base.getNamespace(), "ctm/" + path + ATLAS_SUFFIX);
    }

    // 图集拼接完成后以不可变快照原子发布，避免与后台区块构建线程并发读写
    public static void stitch(TextureAtlas atlas) {
        List<Map.Entry<ResourceLocation, CTMLayout>> entries;
        synchronized (CTMTextures.class) {
            entries = List.copyOf(LAYOUTS.entrySet());
        }
        Map<ResourceLocation, TextureAtlasSprite> bases = new HashMap<>();
        Map<ResourceLocation, TextureAtlasSprite> atlases = new HashMap<>();
        Map<ResourceLocation, CTMLayout> layoutsBySprite = new HashMap<>();
        List<ResourceLocation> missing = new ArrayList<>();
        for (Map.Entry<ResourceLocation, CTMLayout> entry : entries) {
            ResourceLocation base = entry.getKey();
            TextureAtlasSprite baseSprite = spriteOrNull(atlas, base);
            if (baseSprite == null) {
                missing.add(base);
                continue;
            }
            bases.put(base, baseSprite);
            CTMLayout layout = entry.getValue();
            if (!layout.connected()) {
                continue;
            }
            TextureAtlasSprite atlasSprite = spriteOrNull(atlas, atlasId(base));
            if (atlasSprite == null) {
                missing.add(base);
                continue;
            }
            atlases.put(baseSprite.contents().name(), atlasSprite);
            layoutsBySprite.put(baseSprite.contents().name(), layout);
        }
        snapshot = new Snapshot(Map.copyOf(bases), Map.copyOf(atlases), Map.copyOf(layoutsBySprite));
        if (!missing.isEmpty()) {
            Log.LOGGER.warn("Connected texture atlas is missing, affected blocks will use plain textures: {}", missing);
        }
    }

    @Nullable
    private static TextureAtlasSprite spriteOrNull(TextureAtlas atlas, ResourceLocation location) {
        try {
            TextureAtlasSprite sprite = atlas.getSprite(location);
            // 缺失时 getSprite 返回 missing 占位贴图，需排除
            if (sprite == null
                    || MissingTextureAtlasSprite.getLocation()
                            .equals(sprite.contents().name())) {
                return null;
            }
            return sprite;
        } catch (Exception e) {
            return null;
        }
    }

    @Nullable
    public static TextureAtlasSprite baseSprite(ResourceLocation base) {
        return snapshot.bases().get(base);
    }

    @Nullable
    public static TextureAtlasSprite atlasFor(TextureAtlasSprite base) {
        return snapshot.atlases().get(base.contents().name());
    }

    // 未登记或未成功拼接图集的底图返回 null
    @Nullable
    static CTMLayout layoutFor(TextureAtlasSprite base) {
        return snapshot.layoutsBySprite().get(base.contents().name());
    }
}

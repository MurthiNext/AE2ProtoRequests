package com.murthinext.ae2pr.item.proto_terminal.story;

import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

// 剧情树
public record Tree(String language, List<Node> nodes, String program, List<StoryFunctionCall> scriptServerCalls) {

    public record Node(
            String id,
            String entry,
            int depth,
            List<String> links,
            int x,
            int y,
            Component title,
            Condition visibleWhen,
            Condition availableWhen,
            @Nullable Component tip,
            @Nullable ResourceLocation image,
            int imageWidth,
            int imageHeight) {}

    public static Tree load() throws IOException {
        Minecraft minecraft = Minecraft.getInstance();
        StoryPack pack = StoryPack.clientOrLoad(minecraft.getResourceManager());
        StorySyncGuard.assertClientMatchesServer(pack);
        return fromPack(pack, minecraft.getLanguageManager().getSelected(), minecraft.getResourceManager());
    }

    static Tree fromPack(StoryPack pack, String selectedLanguage, @Nullable ResourceManager clientImages)
            throws IOException {
        StoryPack.LanguagePack selected = pack.selectLanguage(selectedLanguage);
        String resolvedLanguage = selected.language();
        List<Node> nodes = new ArrayList<>(pack.nodeDefinitions().size());
        for (StoryPack.NodeDefinition def : pack.nodeDefinitions()) {
            if (def.image() != null
                    && clientImages != null
                    && clientImages.getResource(def.image()).isEmpty()) {
                throw new IOException("Story image does not exist: " + def.image());
            }
            nodes.add(new Node(
                    def.id(),
                    def.entry(),
                    def.depth(),
                    def.links(),
                    def.x(),
                    def.y(),
                    pack.resolveTitle(resolvedLanguage, def),
                    def.visibleWhen(),
                    def.availableWhen(),
                    pack.resolveLockedTip(resolvedLanguage, def),
                    def.image(),
                    def.imageWidth(),
                    def.imageHeight()));
        }
        return new Tree(resolvedLanguage, List.copyOf(nodes), selected.program(), selected.scriptServerCalls());
    }
}

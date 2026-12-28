package com.murthinext.ae2pr.item.proto_terminal.story.client;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryDigest;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryPack;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 客户端剧情一致性守卫：保存握手阶段服务端权威摘要，并在热重载与打开终端时持续核验
@OnlyIn(Dist.CLIENT)
final class StorySyncGuard {

    private static volatile StoryDigest serverDigest;

    private StorySyncGuard() {}

    static StoryDigest prepareHandshakeResponse(StoryDigest expectedServerDigest) {
        if (StoryPack.client() == null && StoryPack.lastClientError() == null) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null && minecraft.getResourceManager() != null) {
                StoryPack.reloadClient(minecraft.getResourceManager());
            }
        }
        StoryDigest clientDigest = StoryPack.clientDigest();
        if (expectedServerDigest.matches(clientDigest)) {
            serverDigest = expectedServerDigest;
        } else {
            ae2pr.LOGGER.warn(
                    "Client story pack differs from server during handshake ({}): server={}, client={}",
                    expectedServerDigest.describeDifference(clientDigest),
                    expectedServerDigest.shortHash(),
                    clientDigest.shortHash());
        }
        return clientDigest;
    }

    static void reset() {
        serverDigest = null;
    }

    static void assertClientMatchesServer(StoryPack clientPack) throws IOException {
        StoryDigest expected = serverDigest;
        if (expected == null) {
            return;
        }
        if (clientPack == null || !expected.matches(clientPack.digest())) {
            String diff = expected.describeDifference(clientPack == null ? StoryDigest.INVALID : clientPack.digest());
            throw new IOException("Story pack differs from server (" + diff + ")");
        }
    }

    static void verifyAfterClientReload(StoryPack reloaded) {
        StoryDigest expected = serverDigest;
        if (expected == null) {
            return;
        }
        StoryDigest actual = reloaded == null ? StoryDigest.INVALID : reloaded.digest();
        if (expected.matches(actual)) {
            return;
        }
        String diff = expected.describeDifference(actual);
        ae2pr.LOGGER.error("Client story pack changed after reload and no longer matches server: {}", diff);
        disconnect(expected, actual);
    }

    static void verifyServerReload(StoryDigest newServerDigest) {
        serverDigest = newServerDigest;
        StoryPack local = StoryPack.client();
        StoryDigest actual = local == null ? StoryDigest.INVALID : local.digest();
        if (newServerDigest.matches(actual)) {
            return;
        }
        String diff = newServerDigest.describeDifference(actual);
        ae2pr.LOGGER.error("Server reloaded story pack and client no longer matches: {}", diff);
        disconnect(newServerDigest, actual);
    }

    private static void disconnect(StoryDigest expected, StoryDigest actual) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null) {
            return;
        }
        Component reason =
                Component.translatable("disconnect.ae2pr.story_mismatch", expected.shortHash(), actual.shortHash());
        minecraft.execute(() -> {
            ClientPacketListener active = minecraft.getConnection();
            if (active != null) {
                active.getConnection().disconnect(reason);
            }
        });
    }
}

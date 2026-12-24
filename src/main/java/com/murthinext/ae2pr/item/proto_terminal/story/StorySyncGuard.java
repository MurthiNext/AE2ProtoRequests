package com.murthinext.ae2pr.item.proto_terminal.story;

import com.murthinext.ae2pr.ae2pr;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

/**
 * 客户端剧情一致性守卫：保存握手阶段服务端下发的权威摘要，并在资源热重载与打开终端时持续核验。
 */
public final class StorySyncGuard {

    private static volatile StoryPack.Digest serverDigest;

    private StorySyncGuard() {}

    public static void acceptServerDigest(StoryPack.Digest digest) {
        serverDigest = digest;
    }

    public static StoryPack.Digest prepareHandshakeResponse(StoryPack.Digest expectedServerDigest) {
        if (StoryPack.client() == null && StoryPack.lastClientError() == null) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null && minecraft.getResourceManager() != null) {
                StoryPack.reloadClient(minecraft.getResourceManager());
            }
        }
        StoryPack.Digest clientDigest = StoryPack.clientDigest();
        if (expectedServerDigest.matches(clientDigest)) {
            acceptServerDigest(expectedServerDigest);
        } else {
            ae2pr.LOGGER.warn(
                    "Client story pack differs from server during handshake ({}): server={}, client={}",
                    expectedServerDigest.describeDifference(clientDigest),
                    expectedServerDigest.shortHash(),
                    clientDigest.shortHash());
        }
        return clientDigest;
    }

    public static StoryPack.Digest serverDigest() {
        return serverDigest;
    }

    public static void reset() {
        serverDigest = null;
    }

    public static void assertClientMatchesServer(StoryPack clientPack) throws IOException {
        StoryPack.Digest expected = serverDigest;
        if (expected == null) {
            return;
        }
        if (clientPack == null || !expected.matches(clientPack.digest())) {
            String diff =
                    expected.describeDifference(clientPack == null ? StoryPack.Digest.INVALID : clientPack.digest());
            throw new IOException("Story pack differs from server (" + diff + ")");
        }
    }

    public static void verifyAfterClientReload(StoryPack reloaded) {
        StoryPack.Digest expected = serverDigest;
        if (expected == null) {
            return;
        }
        StoryPack.Digest actual = reloaded == null ? StoryPack.Digest.INVALID : reloaded.digest();
        if (expected.matches(actual)) {
            return;
        }
        String diff = expected.describeDifference(actual);
        ae2pr.LOGGER.error("Client story pack changed after reload and no longer matches server: {}", diff);
        disconnect(expected, actual);
    }

    public static void verifyServerReload(StoryPack.Digest newServerDigest) {
        serverDigest = newServerDigest;
        StoryPack local = StoryPack.client();
        StoryPack.Digest actual = local == null ? StoryPack.Digest.INVALID : local.digest();
        if (newServerDigest.matches(actual)) {
            return;
        }
        String diff = newServerDigest.describeDifference(actual);
        ae2pr.LOGGER.error("Server reloaded story pack and client no longer matches: {}", diff);
        disconnect(newServerDigest, actual);
    }

    private static void disconnect(StoryPack.Digest expected, StoryPack.Digest actual) {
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

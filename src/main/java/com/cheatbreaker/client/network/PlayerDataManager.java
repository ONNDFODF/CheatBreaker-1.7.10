package com.cheatbreaker.client.network;

import com.cheatbreaker.client.CheatBreaker;
import com.cheatbreaker.client.mod.impl.NametagMod;
import com.cheatbreaker.client.mod.impl.NickHiderMod;
import com.google.common.base.Charsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

public class PlayerDataManager {
    /** Colour the bundled white logo textures are authored in, used until the Nametag module is up. */
    private static final int DEFAULT_LOCAL_LOGO_COLOR = 0xFFFFFF;

    public Map<UUID, PlayerData> players = new HashMap<>();
    /** The entry this client uses for its own account; null until {@link #registerLocalPlayer()} ran. */
    private PlayerData localPlayerData;

    public String formatUuid(String str) {
        try {
            return UUID.fromString(str.replaceFirst("(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)", "$1-$2-$3-$4-$5"))
                .toString();
        } catch (IllegalArgumentException e) {
            return str;
        }
    }

    public PlayerData findPlayerData(String str) {
        return this.players.get(UUID.fromString(this.formatUuid(str)));
    }

    public boolean isValidUuid(String str) {
        try {
            String str2 = UUID.fromString(str.replaceFirst("(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)", "$1-$2-$3-$4-$5"))
                .toString();
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public boolean containsPlayerName(String str, boolean flag) {
        NickHiderMod nickHiderMod = CheatBreaker.getInstance().getModManager().nickHiderMod;
        if (flag) {
            try {
                for (PlayerData playerData : this.players.values()) {
                    if (str.contains(playerData.getName()) || nickHiderMod.hideRealName.getBooleanValue() && str.contains(nickHiderMod.customNameString.getStringValue())) {
                        return true;
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else {
            try {
                for (UUID uuid : this.players.keySet()) {
                    if (UUID.fromString(str).equals(uuid)) {
                        return true;
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        return false;
    }

    public Map<UUID, PlayerData> getPlayers() {
        return this.players;
    }

    public PlayerData findPlayerInText(String str) {
        NickHiderMod nickHiderMod = CheatBreaker.getInstance().getModManager().nickHiderMod;

        for (PlayerData playerData : this.players.values()) {
            if (str.contains(playerData.getName())) {
                return playerData;
            }

            if (nickHiderMod.hideRealName.getBooleanValue() && str.contains(nickHiderMod.customNameString.getStringValue())) {
                return this.findPlayerData(Minecraft.getMinecraft().getSession().getPlayerID());
            }
        }

        return null;
    }

    /**
     * Builds the {@link PlayerData} the player-assets server used to send for your own account.
     *
     * <p>Your own nametag, your tab-list row and the friends-list header all resolve a name back to
     * this map, so without an entry the CB logo next to your own name cannot be drawn. The entry is
     * filed under every UUID this client can observe for itself: the session UUID (singleplayer and
     * online mode) and the OfflinePlayer UUID the game derives from the name (SMP in offline mode).
     * Data pushed by the server overwrites it the moment the real packet arrives.
     */
    public PlayerData registerLocalPlayer() {
        Minecraft minecraft = Minecraft.getMinecraft();
        Session session = minecraft == null ? null : minecraft.getSession();
        if (session == null || session.getUsername() == null || session.getUsername().isEmpty()) {
            return null;
        }

        String name = session.getUsername();
        // text is the label the friends list prints for you; the name keeps that header identical
        // to the "no data" fallback it replaces.
        PlayerData playerData = new PlayerData(name, name, "", this.localLogoColors(), this.localBadgeColors());
        this.localPlayerData = playerData;
        this.players.put(offlineUuid(name), playerData);

        UUID sessionId = this.parseUuid(session.getPlayerID());
        if (sessionId != null) {
            this.players.put(sessionId, playerData);
        }

        return playerData;
    }

    public PlayerData getLocalPlayerData() {
        return this.localPlayerData;
    }

    /**
     * The nametag logo is drawn from two textures: layer 0 is the "C", layer 1 the "B". Each layer
     * follows its own setting, so the mark can be one tone or two.
     */
    private List<Integer> localLogoColors() {
        NametagMod nametagMod = this.nametagMod();
        if (nametagMod == null) {
            return Arrays.asList(DEFAULT_LOCAL_LOGO_COLOR, DEFAULT_LOCAL_LOGO_COLOR);
        }
        return Arrays.asList(
            nametagMod.ownLogoColor.getColorValue() & 0xFFFFFF,
            nametagMod.ownLogoSecondColor.getColorValue() & 0xFFFFFF
        );
    }

    /** The friends list tints your own badge with the first letter's colour. */
    private List<Integer> localBadgeColors() {
        NametagMod nametagMod = this.nametagMod();
        int color = nametagMod == null ? DEFAULT_LOCAL_LOGO_COLOR : nametagMod.ownLogoColor.getColorValue() & 0xFFFFFF;
        return Collections.singletonList(color);
    }

    /** Null until the mods exist; the local entry is also built before the first world loads. */
    private NametagMod nametagMod() {
        CheatBreaker cheatBreaker = CheatBreaker.getInstance();
        if (cheatBreaker == null || cheatBreaker.getModManager() == null) {
            return null;
        }
        return cheatBreaker.getModManager().nametagMod;
    }

    /** Same derivation the game uses for an account without a Mojang profile. */
    private static UUID offlineUuid(String str) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + str).getBytes(Charsets.UTF_8));
    }

    private UUID parseUuid(String str) {
        if (str == null || str.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(this.formatUuid(str));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}

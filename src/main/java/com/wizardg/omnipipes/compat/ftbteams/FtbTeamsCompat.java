package com.wizardg.omnipipes.compat.ftbteams;

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;

import java.util.UUID;

// Only loaded when FTB Teams is installed.
public class FtbTeamsCompat {
    public static boolean sameTeam(UUID a, UUID b) {
        return FTBTeamsAPI.api().isManagerLoaded() && FTBTeamsAPI.api().getManager().arePlayersInSameTeam(a, b);
    }
}

package dev.hoi.client.map.scene;

public enum SceneArrowRank {
    MAGNET, VIRTUAL, MOVE, OFFENCE, BLITZ, BLITZ_MOVE, FRONT, GROUP_SECTION, FALLBACK, ROOT, INVASION, AIR_MISSION, AIR_TRANSFER, GROUP_OFFENCE, GROUP_MOVE, GROUP_FRONT, GROUP_FRONT_WHOLE, NETWORK, PARADROP;
    public int order(int position){return ordinal()+1<<20|position;}
}

package com.miflix.native2.data;
/** The UDP channel answers only an exact challenge. It never pairs or carries playback data. */
public final class LocalCastDiscoveryRP323 {
    private LocalCastDiscoveryRP323(){}
    private static final String ASK="BRUNIO_CAST_DISCOVER_V1 ";
    private static final String REPLY="BRUNIO_CAST_RECEIVER_V1 ";
    public static String query(String nonce){if(!nonce.matches("[0-9a-f]{32}"))throw new IllegalArgumentException();return ASK+nonce;}
    public static String reply(String query){if(!query.startsWith(ASK))return null;String nonce=query.substring(ASK.length());return nonce.matches("[0-9a-f]{32}")?REPLY+nonce:null;}
    public static boolean matches(String response,String nonce){return nonce.matches("[0-9a-f]{32}") && response.equals(REPLY+nonce);}
}

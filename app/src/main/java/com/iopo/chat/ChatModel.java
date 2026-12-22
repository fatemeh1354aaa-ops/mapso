package com.iopo.chat;

public final class ChatModel {
    public final String id;
    public final String name;
    public final String lastMessage;
    public final String time;
    public final int unreadCount;
    public final boolean group;

    public ChatModel(String id, String name, String lastMessage, String time, int unreadCount, boolean group) {
        this.id = id;
        this.name = name;
        this.lastMessage = lastMessage;
        this.time = time;
        this.unreadCount = unreadCount;
        this.group = group;
    }
}
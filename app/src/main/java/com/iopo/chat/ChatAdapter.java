package com.iopo.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public final class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatHolder> {
    public interface OnChatClickListener {
        void onChatClick(ChatModel chat);
    }

    private final List<ChatModel> items = new ArrayList<>();
    private OnChatClickListener listener;

    public ChatAdapter(OnChatClickListener listener) {
        this.listener = listener;
    }

    public void setOnChatClickListener(OnChatClickListener listener) { this.listener = listener; }

    public void submitList(List<ChatModel> chats) {
        items.clear();
        if (chats != null) items.addAll(chats);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat, parent, false);
        return new ChatHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatHolder holder, int position) {
        ChatModel chat = items.get(position);
        holder.name.setText(chat.name);
        holder.lastMessage.setText(chat.lastMessage == null ? "" : chat.lastMessage);
        holder.avatarLetter.setText(chat.group ? "👥" : firstLetter(chat.name));
        holder.time.setText(chat.time == null ? "" : chat.time);
        holder.time.setVisibility(chat.time == null || chat.time.isEmpty() ? View.GONE : View.VISIBLE);
        holder.unread.setText(String.valueOf(chat.unreadCount));
        holder.unread.setVisibility(chat.unreadCount > 0 ? View.VISIBLE : View.GONE);
        holder.itemView.setOnClickListener(v -> {
            v.animate().scaleX(0.985f).scaleY(0.985f).setDuration(70)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()).start();
            if (listener != null) listener.onChatClick(chat);
        });
    }

    private String firstLetter(String value) {
        if (value == null || value.trim().isEmpty()) return "?";
        return value.trim().substring(0, 1).toUpperCase();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ChatHolder extends RecyclerView.ViewHolder {
        final TextView name, lastMessage, time, unread, avatarLetter;

        ChatHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.chatName);
            lastMessage = itemView.findViewById(R.id.chatLastMessage);
            time = itemView.findViewById(R.id.chatTime);
            unread = itemView.findViewById(R.id.chatUnreadBadge);
            avatarLetter = itemView.findViewById(R.id.chatAvatarLetter);
        }
    }
}
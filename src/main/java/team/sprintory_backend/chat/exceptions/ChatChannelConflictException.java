package team.sprintory_backend.chat.exceptions;

public class ChatChannelConflictException extends RuntimeException {
    public ChatChannelConflictException(String message) {
        super(message);
    }
}

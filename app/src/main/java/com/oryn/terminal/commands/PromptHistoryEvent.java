package com.oryn.terminal.commands;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

/** Decodes one private, shell-confirmed event as data. Never read this from the PTY output. */
final class PromptHistoryEvent {
    static final int MAX_BYTES = 4 + 256 * 4 + 1;

    private PromptHistoryEvent() {}

    // Wire format: ASCII exit status, LF, UTF-8 command, LF.
    static boolean record(CommandSuggestionHistory history, String workspace, byte[] payload)
            throws java.io.IOException {
        if (payload == null || payload.length < 4 || payload.length > MAX_BYTES
                || payload[payload.length - 1] != '\n') return false;
        int offset = 0;
        int status = 0;
        while (offset < payload.length && payload[offset] >= '0' && payload[offset] <= '9') {
            if (offset >= 3 || (offset > 0 && payload[0] == '0')) return false;
            status = status * 10 + payload[offset++] - '0';
        }
        if (offset == 0 || offset >= payload.length - 2 || payload[offset] != '\n' || status > 255) {
            return false;
        }
        final String command;
        try {
            command = StandardCharsets.UTF_8.newDecoder()
                    .decode(ByteBuffer.wrap(payload, offset + 1, payload.length - offset - 2)).toString();
        } catch (CharacterCodingException invalidUtf8) {
            return false;
        }
        return history.recordConfirmed(workspace, command, status);
    }
}

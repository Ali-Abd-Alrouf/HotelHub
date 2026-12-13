package com.hotelhub.rooms;

import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RoomLoader {
    private final Map<String, RoomCreator> creators;

    public RoomLoader(Map<String, RoomCreator> creators) {
        this.creators = Map.copyOf(creators);
    }

    public List<Room> load() {
        var stream = RoomLoader.class.getResourceAsStream("/rooms.txt");
        if (stream == null) {
            throw new RoomLoadingException("Missing rooms.txt on the classpath");
        }
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return readRooms(reader);
        } catch (IOException e) {
            throw new RoomLoadingException("Could not read rooms.txt", e);
        }
    }

    List<Room> readRooms(BufferedReader reader) throws IOException {
        Map<Integer, Room> rooms = new LinkedHashMap<>();
        int lineNumber = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }

            String context = "rooms.txt line " + lineNumber + ": ";
            Room room = parseRoom(line, context);
            if (rooms.putIfAbsent(room.getNumber(), room) != null) {
                throw new RoomLoadingException(context + "duplicate room " + room.getNumber());
            }
        }
        return List.copyOf(rooms.values());
    }

    private Room parseRoom(String line, String context) {
        String[] fields = line.split(";", -1);
        if (fields.length < 2 || fields.length > 3) {
            throw new RoomLoadingException(context + "expected TYPE;NUMBER[;STATUS]");
        }

        String type = fields[0].strip();
        RoomCreator creator = creators.get(type);
        if (creator == null) {
            throw new RoomLoadingException(context + "unknown room type '" + type + "'");
        }

        int number;
        try {
            number = Integer.parseInt(fields[1].strip());
        } catch (NumberFormatException e) {
            throw new RoomLoadingException(context + "invalid room number '" + fields[1] + "'", e);
        }
        if (number <= 0) {
            throw new RoomLoadingException(context + "room number must be positive");
        }

        RoomStatus status = RoomStatus.AVAILABLE;
        if (fields.length == 3) {
            try {
                status = RoomStatus.valueOf(fields[2].strip());
            } catch (IllegalArgumentException e) {
                throw new RoomLoadingException(context + "invalid status '" + fields[2] + "'", e);
            }
        }
        return creator.create(number, status);
    }
}

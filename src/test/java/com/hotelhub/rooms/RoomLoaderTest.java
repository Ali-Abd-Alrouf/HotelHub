package com.hotelhub.rooms;

import com.hotelhub.model.DoubleRoom;
import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;
import com.hotelhub.model.SingleRoom;
import com.hotelhub.model.SuiteRoom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Map;

import static com.hotelhub.model.RoomStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class RoomLoaderTest {
    private final RoomLoader loader = new RoomLoader(Map.of(
            "SINGLE", new SingleRoomCreator(),
            "DOUBLE", new DoubleRoomCreator(),
            "SUITE", new SuiteRoomCreator()
    ));

    @Test
    void loadsAllProvidedRoomsInFileOrder() {
        List<Room> rooms = loader.load();
        assertEquals(List.of(101, 102, 103, 201, 202, 203, 301, 302),
                rooms.stream().map(Room::getNumber).toList());
        assertEquals(List.of(SingleRoom.class, SingleRoom.class, SingleRoom.class,
                        DoubleRoom.class, DoubleRoom.class, DoubleRoom.class,
                        SuiteRoom.class, SuiteRoom.class),
                rooms.stream().map(Room::getClass).toList());
        assertEquals(List.of(AVAILABLE, AVAILABLE, AVAILABLE, AVAILABLE,
                        AVAILABLE, AVAILABLE, AVAILABLE, MAINTENANCE),
                rooms.stream().map(Room::getStatus).toList());
        assertFalse(rooms.get(7).isBookable());
        assertThrows(UnsupportedOperationException.class, rooms::clear);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SINGLE", "UNKNOWN;101", "SINGLE;abc", "DOUBLE;0",
            "SINGLE;", "SUITE;302;BROKEN", "DOUBLE;201;", "SINGLE;101;DIRTY;extra",
            "SINGLE;101\nDOUBLE;101"})
    void rejectsInvalidDataWithLineNumber(String data) {
        RoomLoadingException error = assertThrows(RoomLoadingException.class,
                () -> loader.readRooms(new BufferedReader(new StringReader(data))));
        assertTrue(error.getMessage().contains("line " + data.lines().count()));
    }

    @Test
    void acceptsNewCreatorAndSkipsCommentsAndBlankLines() throws IOException {
        RoomCreator testCreator = new RoomCreator() {
            @Override
            public Room create(int number, RoomStatus status) {
                return new SingleRoom(number, status);
            }
        };
        RoomLoader extended = new RoomLoader(Map.of("TEST", testCreator));
        String data = "# test rooms\n\nTEST;401;DIRTY";
        List<Room> rooms = extended.readRooms(new BufferedReader(new StringReader(data)));
        assertEquals(1, rooms.size());
        assertEquals(401, rooms.get(0).getNumber());
        assertEquals(DIRTY, rooms.get(0).getStatus());
        assertEquals(SingleRoom.class, rooms.get(0).getClass());
    }
}

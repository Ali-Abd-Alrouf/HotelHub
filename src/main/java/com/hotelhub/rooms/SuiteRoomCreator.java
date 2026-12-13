package com.hotelhub.rooms;

import com.hotelhub.model.SuiteRoom;
import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;

public class SuiteRoomCreator extends RoomCreator {
    @Override
    public Room create(int number, RoomStatus status) {
        return new SuiteRoom(number, status);
    }
}

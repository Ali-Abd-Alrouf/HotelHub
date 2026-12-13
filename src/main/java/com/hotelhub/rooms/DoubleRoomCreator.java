package com.hotelhub.rooms;

import com.hotelhub.model.DoubleRoom;
import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;

public class DoubleRoomCreator extends RoomCreator {
    @Override
    public Room create(int number, RoomStatus status) {
        return new DoubleRoom(number, status);
    }
}

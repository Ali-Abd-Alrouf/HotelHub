package com.hotelhub.rooms;

import com.hotelhub.model.SingleRoom;
import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;

public class SingleRoomCreator extends RoomCreator {
    @Override
    public Room create(int number, RoomStatus status) {
        return new SingleRoom(number, status);
    }
}

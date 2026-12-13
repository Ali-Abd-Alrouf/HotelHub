package com.hotelhub.rooms;

import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;

public abstract class RoomCreator {
    public abstract Room create(int number, RoomStatus status);
}

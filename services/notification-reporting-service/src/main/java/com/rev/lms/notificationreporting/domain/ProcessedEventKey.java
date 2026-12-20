package com.rev.lms.notificationreporting.domain;

import java.io.Serializable;

public class ProcessedEventKey implements Serializable {
    public String eventId;
    public String consumerName;

    public ProcessedEventKey() {}

    public ProcessedEventKey(String eventId, String consumerName) {
        this.eventId = eventId;
        this.consumerName = consumerName;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof ProcessedEventKey that)) return false;
        return eventId.equals(that.eventId) && consumerName.equals(that.consumerName);
    }

    @Override
    public int hashCode() {
        return 31 * eventId.hashCode() + consumerName.hashCode();
    }
}

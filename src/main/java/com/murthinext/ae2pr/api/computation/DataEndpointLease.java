package com.murthinext.ae2pr.api.computation;

public interface DataEndpointLease {

    DataEndpointRole role();

    boolean isActive();

    void release();
}

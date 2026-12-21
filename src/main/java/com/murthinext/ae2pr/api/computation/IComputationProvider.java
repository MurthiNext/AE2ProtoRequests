package com.murthinext.ae2pr.api.computation;

import appeng.api.networking.IGridNodeService;

public interface IComputationProvider extends IGridNodeService {

    long getComputationCapacity();
}

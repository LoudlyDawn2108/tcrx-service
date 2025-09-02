package com.tcrx.scheduler.service;

import com.tcrx.scheduler.api.DispatchService;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Implementation of the public DispatchService API.
 * This facade delegates to internal scheduler services while maintaining module boundaries.
 */
@Service
public class DispatchServiceImpl implements DispatchService {
    
    private final DispatchChannel dispatchChannel;
    
    public DispatchServiceImpl(DispatchChannel dispatchChannel) {
        this.dispatchChannel = dispatchChannel;
    }
    
    @Override
    public void submitForDispatch(UUID jobId) {
        dispatchChannel.dispatch(jobId);
    }
    
    @Override
    public boolean hasCapacity() {
        return dispatchChannel.size() < 1000; // Default capacity check
    }
    
    @Override
    public int getQueueSize() {
        return dispatchChannel.size();
    }
    
    @Override
    public void forceDispatch(UUID jobId) {
        dispatchChannel.dispatch(jobId); // Same as regular dispatch for now
    }
}

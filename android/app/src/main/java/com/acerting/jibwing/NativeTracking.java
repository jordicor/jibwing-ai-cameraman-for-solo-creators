package com.acerting.jibwing;

import java.util.List;
import java.util.Map;

/** Only transports with confirmed native target selection implement this interface. */
interface NativeTracking {
    Map<String,Object> selfieTracking(Boolean enabled) throws Exception;
    Map<String,Object> trackingView() throws Exception;
    Map<String,Object> trackingStatus() throws Exception;
    Map<String,Object> trackingObservation() throws Exception;
    Map<String,Object> startTracking(String viewId,List<?> box,Runnable beforeWrite) throws Exception;
    Map<String,Object> stopTracking(Integer targetId) throws Exception;
}

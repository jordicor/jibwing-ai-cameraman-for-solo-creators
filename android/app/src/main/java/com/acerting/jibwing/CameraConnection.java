package com.acerting.jibwing;

import java.util.Map;

/** The camera operations shared by the Pocket's Wi-Fi and USB transports. */
interface CameraConnection extends AutoCloseable {
    Map<String,Object> status() throws Exception;
    Map<String,Object> picture() throws Exception;
    Map<String,Object> zoom(Double factor) throws Exception;
    Map<String,Object> move(String direction, double seconds, double speed) throws Exception;
    /** Points at an absolute direction in degrees of the Pocket's body (pan 0 its front, lens away from its screen, 180
     *  its selfie side; tilt 0 level), where the transport knows its angles. A null tilt turns the pan alone. */
    Map<String,Object> aim(double panDegrees, Double tiltDegrees) throws Exception;
    /** Turns continuously at these rates (-1..1 of full speed; right and up positive) until called with 0, 0. */
    void steer(double pan, double tilt) throws Exception;
    Map<String,Object> recording(boolean value) throws Exception;
    void stop() throws Exception;
}

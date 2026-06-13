package com.sandeep.streamingservice.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


//Consumed from kafka topic: video.encoded
//Published by encoding service after FFmpeg processing
@Data
@AllArgsConstructor
@NoArgsConstructor
public class VideoEncodedEvent {

    private String movieId;
    private String hlsUrl;  //master playlist url for streaming
    private String masterPlaylistKey;  //s3 key if master.m3u8
    private boolean success;
    private String errorMessage;  //If encoding failed

}

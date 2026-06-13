package com.sandeep.encodingservice.event;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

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

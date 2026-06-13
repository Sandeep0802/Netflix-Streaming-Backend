package com.sandeep.video_service.event;

//Event is published to kafka when a video is uploaded to s3
//Encoding service consume this to start FFmpeg processing


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class VideoUploadedEvent {

    private String movieId;
    private String videoKey;
    private String bucketName;
    private String originalFileName;
    private long fileSizeBytes;

}

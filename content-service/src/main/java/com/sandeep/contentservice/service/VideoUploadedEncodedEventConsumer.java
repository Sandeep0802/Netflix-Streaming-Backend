package com.sandeep.contentservice.service;


import com.sandeep.contentservice.model.VideoStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import java.util.Map;


//this content service consume both video.uploaded and video.encoded event from kafka
// this is because after video uploaded we have to update movie status to upload
// same with encoding after encoding we have to update encoding url video key in movie
//thats why we have to consume both events


@Service
@Slf4j
public class VideoUploadedEncodedEventConsumer {

    private final ContentService contentService;

    public VideoUploadedEncodedEventConsumer(ContentService contentService) {
        this.contentService = contentService;
    }

     @KafkaListener(topics = "video.uploaded")
     public void consumeVideoUploadedEvent(@Payload Map<String,Object> payload){
        String movieId=payload.get("movieId").toString();
        String videoKey=payload.get("videoKey").toString();

        log.info("Video Uploaded for movie: {} key: {}",movieId,videoKey);
        contentService.updateVideokey(movieId,videoKey);
     }

     @KafkaListener(topics = "video.encoded")
    public void consumeVideoEncodedEvent(@Payload Map<String,Object> payload){
        String movieId=payload.get("movieId").toString();
        String hlsUrl=payload.get("hlsUrl").toString();
        boolean success= (Boolean) payload.get("success");

        if(success){
            contentService.updateHlskey(movieId,hlsUrl);
        }
        else{
            String errorMessage=payload.get("errorMessage").toString();
            contentService.updateVideoStatus(movieId, VideoStatus.FAILED);
        }

    }
}

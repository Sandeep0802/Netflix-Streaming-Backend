package com.sandeep.encodingservice.service;

import com.sandeep.encodingservice.event.VideoUploadedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class VideoEventConsumer {

     private final EncodingService encodingService;

    public VideoEventConsumer(EncodingService encodingService) {
        this.encodingService = encodingService;
    }

    //Listens to video.uploaded kafka topic
    //Triggers when video service uploads a raw video to s3.

    //Flow:

    // Video Service -> s3 Upload -> Kafka (video.uploaded) ->This consumer ->EncodingService ->FFmpeg ->
                                                       // s3 -> kafka (video.encoded)

    @KafkaListener(topics = "video.uploaded", groupId = "encoding-service-group")
    public void consumeVideoUploadedEvent(VideoUploadedEvent event){
        log.info("Consumed VideoUploadedEvent for movie: {} file: {}",
                event.getMovieId(),event.getOriginalFileName());


        try{
            encodingService.encodeVideo(event);
        }
        catch(Exception e){
           log.error("Filed to process encoding for movie : {} - {}",event.getMovieId(),e.getMessage());
        }
    }





}

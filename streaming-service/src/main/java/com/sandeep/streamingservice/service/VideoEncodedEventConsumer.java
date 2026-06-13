package com.sandeep.streamingservice.service;


import com.sandeep.streamingservice.event.VideoEncodedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class VideoEncodedEventConsumer {

    private final RedisTemplate<String,String> redisTemplate;

    private static final String MASTER_PLAYLIST_KEY_PREFIX="streaming:playlist:";

    public VideoEncodedEventConsumer(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    //Listen to video.encoded kafka topic
    //Stores master playlist key in Redis when encoding is complete
    //This allows StreamingService to quickly find the playlist key by movieId


    @KafkaListener(topics = "video.encoded",groupId = "streaming-service-group")
    public void consumeVideoEncodedEvent(VideoEncodedEvent event){
        log.info("Consumed VideoEncodedEvent for movie: {} success {}",event.getMovieId(),event.isSuccess());

        if(event.isSuccess()){

            //Store master playlist key in redis
            String cacheKey=MASTER_PLAYLIST_KEY_PREFIX+event.getMovieId();
            redisTemplate.opsForValue().set(cacheKey,event.getMasterPlaylistKey());
            log.info("Master playlist key stored in redis for movie: {}",event.getMovieId());
        }

        else{
            log.error("Enocding failed for movie: {} - {} ",event.getMovieId(),event.getErrorMessage());
        }

    }
}

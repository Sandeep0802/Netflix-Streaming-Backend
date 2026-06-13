package com.sandeep.streamingservice.controller;


import com.sandeep.streamingservice.dto.StreamingResponse;
import com.sandeep.streamingservice.service.StreamingService;
import lombok.extern.slf4j.Slf4j;
import org.apache.coyote.Response;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/stream")
@Slf4j
@CrossOrigin(origins = "*")
public class StreamingController {

    private final StreamingService streamingService;
    private final RedisTemplate<String,String> redisTemplate;

    public StreamingController(StreamingService streamingService, RedisTemplate<String, String> redisTemplate) {
        this.streamingService = streamingService;
        this.redisTemplate = redisTemplate;
    }

    private static final String MASTER_PLAYLIST_KEY_PREFIX="streaming:playlist:";

    //Get Streaming url for a movie
    //Returns presigned HLS master playlist url


    @GetMapping("/{movieId}")
    public ResponseEntity<StreamingResponse> getStreamingUrl(
            @PathVariable String movieId
    ){

        log.info("Streaming request for movie: {}",movieId);

        //Get master playlist key from redis
        String playlistKey=redisTemplate.opsForValue().get(MASTER_PLAYLIST_KEY_PREFIX+movieId);

        log.info("Redis key lookup: {}", MASTER_PLAYLIST_KEY_PREFIX + movieId);
        log.info("Playlist key value: {}", playlistKey);

        if(playlistKey==null){
            return ResponseEntity.notFound().build();
        }

        StreamingResponse response=streamingService.getStreamingUrl(movieId,playlistKey);

        return ResponseEntity.ok(response);
    }


    //Server signed m3u8 playlist content
    // called by HLS player for each quality playlist

    @GetMapping("/{movieId}/playlist")
    public ResponseEntity<String> getSignedPlaylist(
            @PathVariable String movieId,
            @RequestParam String path
    ){

         String signedPlaylist=streamingService.getSignedPlaylist(movieId,path);

         return ResponseEntity.ok().header("Content-Type","application/x-mpegURL")
                 .body(signedPlaylist);
    }
}


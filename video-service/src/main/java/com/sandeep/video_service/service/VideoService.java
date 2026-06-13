package com.sandeep.video_service.service;

import com.sandeep.video_service.event.VideoUploadedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.UUID;


@Service
@Slf4j
public class VideoService {

    private final S3Client s3Client;
    private final KafkaTemplate<String, VideoUploadedEvent> kafkaTemplate;

    public VideoService(S3Client s3Client, KafkaTemplate<String, VideoUploadedEvent> kafkaTemplate) {
        this.s3Client = s3Client;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Value("${aws.s3.bucket-name}")
    private String bucketName;

    private static final String VIDEO_UPLOADED_TOPIC = "video.uploaded";

    //Upload Video to AWS S3 and publish VideoUploaded Event to Kafka

    //FLOW:
    // 1. Receive multipart video file
    // 2. Generate unique s3 key
    // 3. Upload to s3
    // 4. Publish VideoUploadedEvent to Kafka
    // 5. Encoding Service picks/consume that event and start encoding (FFmpeg)

    public String uploadVideo(String movieId, MultipartFile file) throws IOException {
        log.info("Starting Video upload for movie: {} file: {}", movieId, file.getOriginalFilename());

        //Generate a unique S3 key for raw video
        //Format: raw/movieId/uuid_filename

        String videoKey = "raw/" + movieId + "/" + UUID.randomUUID() + "-" + file.getOriginalFilename();

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(videoKey)
                .contentType(file.getContentType())
                .contentLength(file.getSize())
                .build();


        try {

            s3Client.putObject(
                    putObjectRequest,
                    RequestBody.fromInputStream(
                            file.getInputStream(),
                            file.getSize()
                    )
            );

        } catch (Exception e) {
            log.error("Failed to upload video to S3", e);
            throw new RuntimeException("Video upload failed", e);
        }

        log.info("Video uploaded to S3 successfully, Key: {}",videoKey);


        //publish event to kafka
        //Encoding service will consume this and start encoding(FFmpeg) processing
         VideoUploadedEvent event=new VideoUploadedEvent(
                 movieId,
                 videoKey,
                 bucketName,
                 file.getOriginalFilename(),
                 file.getSize()
         );

        kafkaTemplate.send(VIDEO_UPLOADED_TOPIC, movieId, event)
                .whenComplete((result, ex) -> {
                    if (ex == null) {
                        log.info("Kafka event sent successfully");
                    } else {
                        log.error("Failed to send Kafka event", ex);
                    }
                });

         log.info("VideoUploadEvent published to kafka for movie: {}",movieId);

         return videoKey;
    }
}

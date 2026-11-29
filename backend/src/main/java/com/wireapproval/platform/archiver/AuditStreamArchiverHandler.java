package com.wireapproval.platform.archiver;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.DynamodbEvent;
import com.amazonaws.services.lambda.runtime.events.models.dynamodb.AttributeValue;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ObjectLockMode;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

public class AuditStreamArchiverHandler implements RequestHandler<DynamodbEvent, Void> {
    private final S3Client s3;
    private final String bucket;
    private final ObjectMapper objectMapper;

    public AuditStreamArchiverHandler() {
        String bucketName = System.getenv("AUDIT_BUCKET_NAME");
        if (bucketName == null || bucketName.isBlank()) {
            throw new IllegalStateException("AUDIT_BUCKET_NAME is not set.");
        }
        this.s3 = S3Client.create();
        this.bucket = bucketName;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public Void handleRequest(DynamodbEvent event, Context context) {
        if (event == null || event.getRecords() == null) {
            throw new IllegalArgumentException("DynamoDB stream event is missing records.");
        }
        for (DynamodbEvent.DynamodbStreamRecord record : event.getRecords()) {
            archive(record);
        }
        return null;
    }

    private void archive(DynamodbEvent.DynamodbStreamRecord record) {
        if (record.getDynamodb() == null || record.getDynamodb().getNewImage() == null) {
            throw new IllegalStateException("Stream record has no new image.");
        }
        Map<String, AttributeValue> image = record.getDynamodb().getNewImage();
        String sk = text(image.get("SK"));
        String transferId = text(image.get("transferId"));
        if (transferId == null && text(image.get("PK")) != null && text(image.get("PK")).startsWith("TRANSFER#")) {
            transferId = text(image.get("PK")).substring("TRANSFER#".length());
        }
        if (sk == null || transferId == null) {
            throw new IllegalStateException("Stream record is missing SK or transfer id.");
        }
        String timestamp = firstText(image, "timestamp", "updatedAt", "createdAt");
        if (timestamp == null) {
            throw new IllegalStateException("Stream record has no timestamp.");
        }
        ZonedDateTime when = Instant.parse(timestamp).atZone(ZoneOffset.UTC);
        String key = "audit/year=%04d/month=%02d/day=%02d/transferId=%s/%s.json".formatted(
                when.getYear(),
                when.getMonthValue(),
                when.getDayOfMonth(),
                transferId,
                sk);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eventName", record.getEventName());
        body.put("item", unwrap(image));
        String json;
        try {
            json = objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not encode the audit record.", ex);
        }
        s3.putObject(PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType("application/json")
                .objectLockMode(ObjectLockMode.GOVERNANCE)
                .objectLockRetainUntilDate(Instant.now().plus(Duration.ofDays(3)))
                .build(), RequestBody.fromString(json));
    }

    private static String firstText(Map<String, AttributeValue> image, String... names) {
        for (String name : names) {
            String value = text(image.get(name));
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String text(AttributeValue value) {
        return value == null ? null : value.getS();
    }

    private static Object unwrap(AttributeValue value) {
        if (value == null) {
            return null;
        }
        if (value.getS() != null) {
            return value.getS();
        }
        if (value.getN() != null) {
            return value.getN();
        }
        if (value.getBOOL() != null) {
            return value.getBOOL();
        }
        if (Boolean.TRUE.equals(value.getNULL())) {
            return null;
        }
        if (value.getL() != null) {
            return value.getL().stream().map(AuditStreamArchiverHandler::unwrap).toList();
        }
        if (value.getM() != null) {
            Map<String, Object> nested = new LinkedHashMap<>();
            value.getM().forEach((key, nestedValue) -> nested.put(key, unwrap(nestedValue)));
            return nested;
        }
        return null;
    }

    private static Map<String, Object> unwrap(Map<String, AttributeValue> image) {
        Map<String, Object> item = new LinkedHashMap<>();
        image.forEach((key, value) -> item.put(key, unwrap(value)));
        return item;
    }
}

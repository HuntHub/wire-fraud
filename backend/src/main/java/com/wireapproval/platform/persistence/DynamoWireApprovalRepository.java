package com.wireapproval.platform.persistence;

import com.wireapproval.platform.identity.TenantScope;
import com.wireapproval.shared.domain.ApprovalTier;
import com.wireapproval.shared.domain.AuditEvent;
import com.wireapproval.shared.domain.EventType;
import com.wireapproval.shared.domain.Gate;
import com.wireapproval.shared.domain.GateStatus;
import com.wireapproval.shared.domain.GateType;
import com.wireapproval.shared.domain.RiskAssessment;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.domain.TransferGraph;
import com.wireapproval.shared.domain.TransferStatus;
import com.wireapproval.shared.domain.VendorProfile;
import com.wireapproval.shared.error.ConflictException;
import com.wireapproval.shared.error.NotFoundException;
import com.wireapproval.shared.error.TransactionConflictException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.CancellationReason;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.Put;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import software.amazon.awssdk.services.dynamodb.model.Update;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class DynamoWireApprovalRepository implements WireApprovalRepository {
    private final DynamoDbClient dynamo;
    private final String tableName;

    public DynamoWireApprovalRepository(DynamoDbClient dynamo, String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalStateException("TABLE_NAME is not set.");
        }
        this.dynamo = dynamo;
        this.tableName = tableName;
    }

    @Override
    public Optional<String> findTransferIdByIdempotencyKey(String clientKey) {
        return getItem(TenantIsolation.idempotencyStorageKey(clientKey), "LOCK").map(item -> required(item, "transferId"));
    }

    @Override
    public void createTransfer(Transfer transfer, AuditEvent firstEvent, String idempotencyKey, long ttlEpochSeconds) {
        String tenantId = TenantScope.require();
        String scopedIdempotencyKey = TenantIsolation.idempotencyStorageKey(idempotencyKey);
        Map<String, AttributeValue> lock = new HashMap<>();
        lock.put("PK", s(scopedIdempotencyKey));
        lock.put("SK", s("LOCK"));
        lock.put("transferId", s(transfer.transferId()));
        lock.put("createdAt", s(transfer.createdAt()));
        lock.put("ttl", n(ttlEpochSeconds));

        Map<String, AttributeValue> metadata = transferItem(transfer, tenantId);
        metadata.put("GSI1PK", s(TenantIsolation.transfersGsiPartitionKey(tenantId)));
        metadata.put("GSI1SK", s(transfer.createdAt() + "#" + transfer.transferId()));

        write(List.of(
                putIfAbsent(lock),
                putIfAbsent(metadata),
                putIfAbsent(eventItem(firstEvent))));
    }

    @Override
    public Optional<Transfer> findTransfer(String transferId) {
        Optional<Map<String, AttributeValue>> item = getItem(pk(transferId), "METADATA");
        if (item.isEmpty()) {
            return Optional.empty();
        }
        TenantIsolation.assertTenantReadable(transferId, str(item.get(), "tenantId"));
        return Optional.of(toTransfer(item.get()));
    }

    @Override
    public Optional<String> findTenantId(String transferId) {
        return getItem(pk(transferId), "METADATA").map(item -> str(item, "tenantId")).filter(id -> id != null && !id.isBlank());
    }

    @Override
    public TransferGraph loadGraph(String transferId) {
        List<Map<String, AttributeValue>> items = queryPartition(pk(transferId));
        Transfer transfer = null;
        List<Gate> gates = new ArrayList<>();
        List<AuditEvent> events = new ArrayList<>();
        for (Map<String, AttributeValue> item : items) {
            String sk = required(item, "SK");
            if ("METADATA".equals(sk)) {
                TenantIsolation.assertTenantReadable(transferId, str(item, "tenantId"));
                transfer = toTransfer(item);
            } else if (sk.startsWith("EVENT#")) {
                events.add(toEvent(item));
            } else if (sk.startsWith("GATE#")) {
                gates.add(toGate(item));
            }
        }
        if (transfer == null) {
            throw new NotFoundException("Wire " + transferId + " was not found.");
        }
        events.sort(Comparator.comparing(AuditEvent::sortKey));
        return new TransferGraph(transfer, List.copyOf(gates), List.copyOf(events));
    }

    @Override
    public List<Transfer> listTransfers() {
        String tenantId = TenantScope.require();
        List<Transfer> transfers = new ArrayList<>();
        Map<String, AttributeValue> startKey = null;
        int pages = 0;
        do {
            if (pages == 20) {
                throw new IllegalStateException("Transfer list exceeded 20 pages.");
            }
            QueryRequest.Builder query = QueryRequest.builder()
                    .tableName(tableName)
                    .indexName("GSI1")
                    .keyConditionExpression("GSI1PK = :pk")
                    .expressionAttributeValues(Map.of(":pk", s(TenantIsolation.transfersGsiPartitionKey(tenantId))))
                    .scanIndexForward(false);
            if (startKey != null) {
                query.exclusiveStartKey(startKey);
            }
            QueryResponse response = dynamo.query(query.build());
            response.items().forEach(item -> transfers.add(toTransfer(item)));
            startKey = response.lastEvaluatedKey().isEmpty() ? null : response.lastEvaluatedKey();
            pages++;
        } while (startKey != null);
        return List.copyOf(transfers);
    }

    @Override
    public Optional<VendorProfile> findVendor(String vendorId) {
        return TenantIsolation.vendorPartitionKeyIfScoped(vendorId)
                .flatMap(pk -> getItem(pk, "BANK_PROFILE"))
                .map(this::toVendor);
    }

    @Override
    public List<VendorProfile> listVendors() {
        String prefix = "TENANT#" + TenantScope.require() + "#VENDOR#";
        List<VendorProfile> vendors = new ArrayList<>();
        Map<String, AttributeValue> startKey = null;
        int pages = 0;
        do {
            if (pages == 20) {
                throw new IllegalStateException("Vendor list exceeded 20 pages.");
            }
            ScanRequest.Builder scan = ScanRequest.builder()
                    .tableName(tableName)
                    .filterExpression("begins_with(PK, :prefix) AND SK = :sk")
                    .expressionAttributeValues(Map.of(
                            ":prefix", s(prefix),
                            ":sk", s("BANK_PROFILE")));
            if (startKey != null) {
                scan.exclusiveStartKey(startKey);
            }
            ScanResponse response = dynamo.scan(scan.build());
            response.items().forEach(item -> vendors.add(toVendor(item)));
            startKey = response.lastEvaluatedKey().isEmpty() ? null : response.lastEvaluatedKey();
            pages++;
        } while (startKey != null);
        vendors.sort(Comparator.comparing(VendorProfile::vendorId));
        return List.copyOf(vendors);
    }

    @Override
    public void putVendor(VendorProfile vendor) {
        try {
            dynamo.putItem(PutItemRequest.builder()
                    .tableName(tableName)
                    .item(vendorItem(vendor))
                    .conditionExpression("attribute_not_exists(PK)")
                    .build());
        } catch (ConditionalCheckFailedException ex) {
            throw new ConflictException("Vendor " + vendor.vendorId() + " already exists.");
        }
    }

    @Override
    public void updateVendor(VendorProfile vendor) {
        try {
            dynamo.putItem(PutItemRequest.builder()
                    .tableName(tableName)
                    .item(vendorItem(vendor))
                    .conditionExpression("attribute_exists(PK)")
                    .build());
        } catch (ConditionalCheckFailedException ex) {
            throw new NotFoundException("Vendor " + vendor.vendorId() + " was not found.");
        }
    }

    private static Map<String, AttributeValue> vendorItem(VendorProfile vendor) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("PK", s(TenantIsolation.vendorPartitionKey(vendor.vendorId())));
        item.put("SK", s("BANK_PROFILE"));
        item.put("vendorId", s(vendor.vendorId()));
        item.put("legalName", s(vendor.legalName()));
        item.put("verifiedRoutingNumber", s(vendor.verifiedRoutingNumber()));
        item.put("verifiedAccountHash", s(vendor.verifiedAccountHash()));
        item.put("demoAccountNumber", s(vendor.demoAccountNumber()));
        item.put("verifiedCallbackPhone", s(vendor.verifiedCallbackPhone()));
        item.put("callbackContactName", s(vendor.callbackContactName()));
        item.put("lastVerifiedAt", s(vendor.lastVerifiedAt()));
        item.put("active", AttributeValue.fromBool(vendor.active()));
        return item;
    }

    @Override
    public void updateExecutionArn(Transfer transfer, String executionArn, String updatedAt) {
        Map<String, AttributeValue> values = new HashMap<>();
        values.put(":arn", s(executionArn));
        values.put(":one", n(1));
        values.put(":updatedAt", s(updatedAt));
        values.put(":expected", n(transfer.version()));
        Update update = Update.builder()
                .tableName(tableName)
                .key(metadataKey(transfer.transferId()))
                .updateExpression("SET executionArn = :arn, version = version + :one, updatedAt = :updatedAt")
                .conditionExpression("version = :expected AND attribute_not_exists(executionArn)")
                .expressionAttributeValues(values)
                .build();
        write(List.of(TransactWriteItem.builder().update(update).build()));
    }

    @Override
    public void transactScore(Transfer current, RiskAssessment assessment, AuditEvent event) {
        Map<String, String> names = Map.of("#status", "status");
        Map<String, AttributeValue> values = new HashMap<>();
        values.put(":status", s(TransferStatus.SCREENING.name()));
        values.put(":one", n(1));
        values.put(":hash", s(event.currentHash()));
        values.put(":updatedAt", s(event.timestamp()));
        values.put(":riskScore", n(assessment.riskScore()));
        values.put(":riskFlags", stringList(assessment.riskFlags()));
        values.put(":tier", s(assessment.approvalTier().name()));
        values.put(":callback", AttributeValue.fromBool(assessment.requiresCallback()));
        values.put(":expected", n(current.version()));
        values.put(":expectedStatus", s(TransferStatus.INITIATED.name()));
        Update update = Update.builder()
                .tableName(tableName)
                .key(metadataKey(current.transferId()))
                .updateExpression("""
                        SET #status = :status, version = version + :one, latestEventHash = :hash, updatedAt = :updatedAt,
                            riskScore = :riskScore, riskFlags = :riskFlags, approvalTier = :tier, requiresCallback = :callback
                        """)
                .conditionExpression("version = :expected AND #status = :expectedStatus")
                .expressionAttributeNames(names)
                .expressionAttributeValues(values)
                .build();
        write(List.of(TransactWriteItem.builder().update(update).build(), putIfAbsent(eventItem(event))));
    }

    @Override
    public void transactOpenGate(Transfer current, TransferStatus status, AuditEvent event, Gate gate) {
        Map<String, String> names = Map.of("#status", "status");
        Map<String, AttributeValue> values = new HashMap<>();
        values.put(":status", s(status.name()));
        values.put(":one", n(1));
        values.put(":hash", s(event.currentHash()));
        values.put(":updatedAt", s(event.timestamp()));
        values.put(":expected", n(current.version()));
        values.put(":expectedStatus", s(current.status().name()));
        Update update = Update.builder()
                .tableName(tableName)
                .key(metadataKey(current.transferId()))
                .updateExpression("SET #status = :status, version = version + :one, latestEventHash = :hash, updatedAt = :updatedAt")
                .conditionExpression("version = :expected AND #status = :expectedStatus")
                .expressionAttributeNames(names)
                .expressionAttributeValues(values)
                .build();
        write(List.of(
                TransactWriteItem.builder().update(update).build(),
                putIfAbsent(eventItem(event)),
                putIfAbsent(gateItem(gate))));
    }

    @Override
    public void putGateIfAbsent(Gate gate) {
        try {
            dynamo.putItem(PutItemRequest.builder()
                    .tableName(tableName)
                    .item(gateItem(gate))
                    .conditionExpression("attribute_not_exists(PK)")
                    .build());
        } catch (ConditionalCheckFailedException ex) {
            Gate existing = loadGraph(gate.transferId()).gates().stream()
                    .filter(candidate -> candidate.gateType() == gate.gateType() && candidate.slot().equals(gate.slot()))
                    .findFirst()
                    .orElseThrow(() -> ex);
            if (existing.status() != GateStatus.PENDING) {
                throw new ConflictException("Gate " + gate.sortKey() + " is already " + existing.status() + ".");
            }
            if (!gate.taskToken().equals(existing.taskToken())) {
                throw new IllegalStateException("Gate " + gate.sortKey() + " is already waiting on a different task token.");
            }
        }
    }

    @Override
    public void transactDecision(Transfer current, Gate gate, AuditEvent event) {
        Map<String, String> names = Map.of("#status", "status");
        Map<String, AttributeValue> metadataValues = new HashMap<>();
        metadataValues.put(":one", n(1));
        metadataValues.put(":hash", s(event.currentHash()));
        metadataValues.put(":updatedAt", s(event.timestamp()));
        metadataValues.put(":expected", n(current.version()));
        Update metadata = Update.builder()
                .tableName(tableName)
                .key(metadataKey(current.transferId()))
                .updateExpression("SET version = version + :one, latestEventHash = :hash, updatedAt = :updatedAt")
                .conditionExpression("version = :expected")
                .expressionAttributeValues(metadataValues)
                .build();

        Map<String, AttributeValue> gateValues = new HashMap<>();
        gateValues.put(":status", s(GateStatus.APPROVED.name()));
        gateValues.put(":pending", s(GateStatus.PENDING.name()));
        gateValues.put(":resolvedBy", s(gate.resolvedBy()));
        gateValues.put(":resolvedAt", s(gate.resolvedAt()));
        gateValues.put(":notes", s(blankToEmpty(gate.notes())));
        Update gateUpdate = Update.builder()
                .tableName(tableName)
                .key(key(pk(current.transferId()), gate.sortKey()))
                .updateExpression("SET #status = :status, resolvedBy = :resolvedBy, resolvedAt = :resolvedAt, notes = :notes")
                .conditionExpression("#status = :pending")
                .expressionAttributeNames(names)
                .expressionAttributeValues(gateValues)
                .build();
        write(List.of(
                TransactWriteItem.builder().update(metadata).build(),
                TransactWriteItem.builder().update(gateUpdate).build(),
                putIfAbsent(eventItem(event))));
    }

    @Override
    public void transactTerminal(Transfer current, TransferStatus status, AuditEvent event, List<Gate> gateUpdates) {
        Map<String, String> names = Map.of("#status", "status");
        Map<String, AttributeValue> values = new HashMap<>();
        values.put(":status", s(status.name()));
        values.put(":one", n(1));
        values.put(":hash", s(event.currentHash()));
        values.put(":updatedAt", s(event.timestamp()));
        values.put(":expected", n(current.version()));
        Update metadata = Update.builder()
                .tableName(tableName)
                .key(metadataKey(current.transferId()))
                .updateExpression("SET #status = :status, version = version + :one, latestEventHash = :hash, updatedAt = :updatedAt")
                .conditionExpression("version = :expected")
                .expressionAttributeNames(names)
                .expressionAttributeValues(values)
                .build();
        List<TransactWriteItem> items = new ArrayList<>();
        items.add(TransactWriteItem.builder().update(metadata).build());
        items.add(putIfAbsent(eventItem(event)));
        for (Gate gate : gateUpdates) {
            Map<String, AttributeValue> gateValues = new HashMap<>();
            gateValues.put(":status", s(gate.status().name()));
            gateValues.put(":pending", s(GateStatus.PENDING.name()));
            gateValues.put(":resolvedAt", s(gate.resolvedAt()));
            gateValues.put(":notes", s(blankToEmpty(gate.notes())));
            String expression = "SET #status = :status, resolvedAt = :resolvedAt, notes = :notes";
            if (gate.resolvedBy() != null) {
                expression += ", resolvedBy = :resolvedBy";
                gateValues.put(":resolvedBy", s(gate.resolvedBy()));
            }
            Update update = Update.builder()
                    .tableName(tableName)
                    .key(key(pk(current.transferId()), gate.sortKey()))
                    .updateExpression(expression)
                    .conditionExpression("#status = :pending")
                    .expressionAttributeNames(names)
                    .expressionAttributeValues(gateValues)
                    .build();
            items.add(TransactWriteItem.builder().update(update).build());
        }
        write(items);
    }

    private void write(List<TransactWriteItem> items) {
        try {
            dynamo.transactWriteItems(TransactWriteItemsRequest.builder().transactItems(items).build());
        } catch (TransactionCanceledException ex) {
            throw translate(ex);
        }
    }

    private RuntimeException translate(TransactionCanceledException ex) {
        boolean conflict = false;
        boolean conditional = false;
        for (CancellationReason reason : ex.cancellationReasons()) {
            if ("TransactionConflict".equals(reason.code())) {
                conflict = true;
            }
            if ("ConditionalCheckFailed".equals(reason.code())) {
                conditional = true;
            }
        }
        if (conflict && !conditional) {
            return new TransactionConflictException(ex);
        }
        if (conditional) {
            return new ConflictException("The wire changed before this update was saved.");
        }
        return ex;
    }

    private List<Map<String, AttributeValue>> queryPartition(String pk) {
        List<Map<String, AttributeValue>> items = new ArrayList<>();
        Map<String, AttributeValue> startKey = null;
        int pages = 0;
        do {
            if (pages == 20) {
                throw new IllegalStateException("Wire partition exceeded 20 pages.");
            }
            QueryRequest.Builder query = QueryRequest.builder()
                    .tableName(tableName)
                    .keyConditionExpression("PK = :pk")
                    .expressionAttributeValues(Map.of(":pk", s(pk)))
                    .consistentRead(true);
            if (startKey != null) {
                query.exclusiveStartKey(startKey);
            }
            QueryResponse response = dynamo.query(query.build());
            items.addAll(response.items());
            startKey = response.lastEvaluatedKey().isEmpty() ? null : response.lastEvaluatedKey();
            pages++;
        } while (startKey != null);
        return items;
    }

    private Optional<Map<String, AttributeValue>> getItem(String pk, String sk) {
        Map<String, AttributeValue> item = dynamo.getItem(GetItemRequest.builder()
                .tableName(tableName)
                .key(key(pk, sk))
                .consistentRead(true)
                .build()).item();
        if (item == null || item.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(item);
    }

    private TransactWriteItem putIfAbsent(Map<String, AttributeValue> item) {
        return TransactWriteItem.builder()
                .put(Put.builder()
                        .tableName(tableName)
                        .item(item)
                        .conditionExpression("attribute_not_exists(PK)")
                        .build())
                .build();
    }

    private Map<String, AttributeValue> transferItem(Transfer transfer, String tenantId) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("PK", s(pk(transfer.transferId())));
        item.put("SK", s("METADATA"));
        item.put("tenantId", s(tenantId));
        item.put("transferId", s(transfer.transferId()));
        putIfPresent(item, "vendorId", transfer.vendorId());
        item.put("vendorName", s(transfer.vendorName()));
        item.put("amount", n(transfer.amount()));
        item.put("currency", s(transfer.currency()));
        item.put("routingNumber", s(transfer.routingNumber()));
        item.put("accountNumberMasked", s(transfer.accountNumberMasked()));
        item.put("accountHash", s(transfer.accountHash()));
        item.put("submittedBy", s(transfer.submittedBy()));
        item.put("status", s(transfer.status().name()));
        item.put("riskScore", n(transfer.riskScore()));
        item.put("riskFlags", stringList(transfer.riskFlags()));
        if (transfer.approvalTier() != null) {
            item.put("approvalTier", s(transfer.approvalTier().name()));
        }
        item.put("requiresCallback", AttributeValue.fromBool(transfer.requiresCallback()));
        putIfPresent(item, "executionArn", transfer.executionArn());
        item.put("latestEventHash", s(transfer.latestEventHash()));
        item.put("version", n(transfer.version()));
        item.put("createdAt", s(transfer.createdAt()));
        item.put("updatedAt", s(transfer.updatedAt()));
        return item;
    }

    private Map<String, AttributeValue> eventItem(AuditEvent event) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("PK", s(pk(event.transferId())));
        item.put("SK", s(event.sortKey()));
        item.put("eventId", s(event.eventId()));
        item.put("transferId", s(event.transferId()));
        item.put("eventType", s(event.eventType().name()));
        item.put("actorId", s(event.actorId()));
        item.put("actorRole", s(event.actorRole()));
        item.put("previousStatus", s(event.previousStatus()));
        item.put("newStatus", s(event.newStatus()));
        putIfPresent(item, "notes", event.notes());
        item.put("prevEventHash", s(event.prevEventHash()));
        item.put("currentHash", s(event.currentHash()));
        item.put("timestamp", s(event.timestamp()));
        return item;
    }

    private Map<String, AttributeValue> gateItem(Gate gate) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("PK", s(pk(gate.transferId())));
        item.put("SK", s(gate.sortKey()));
        item.put("transferId", s(gate.transferId()));
        item.put("gateType", s(gate.gateType().name()));
        item.put("slot", s(gate.slot()));
        item.put("taskToken", s(gate.taskToken()));
        item.put("requiredRole", s(gate.requiredRole().name()));
        item.put("status", s(gate.status().name()));
        putIfPresent(item, "resolvedBy", gate.resolvedBy());
        putIfPresent(item, "resolvedAt", gate.resolvedAt());
        putIfPresent(item, "notes", gate.notes());
        return item;
    }

    private Transfer toTransfer(Map<String, AttributeValue> item) {
        String tier = str(item, "approvalTier");
        return new Transfer(
                required(item, "transferId"),
                str(item, "vendorId"),
                required(item, "vendorName"),
                new BigDecimal(required(item, "amount")),
                required(item, "currency"),
                required(item, "routingNumber"),
                required(item, "accountNumberMasked"),
                required(item, "accountHash"),
                required(item, "submittedBy"),
                TransferStatus.valueOf(required(item, "status")),
                Integer.parseInt(required(item, "riskScore")),
                strings(item.get("riskFlags")),
                tier == null ? null : ApprovalTier.valueOf(tier),
                item.get("requiresCallback") != null && Boolean.TRUE.equals(item.get("requiresCallback").bool()),
                str(item, "executionArn"),
                required(item, "latestEventHash"),
                Long.parseLong(required(item, "version")),
                required(item, "createdAt"),
                required(item, "updatedAt"));
    }

    private AuditEvent toEvent(Map<String, AttributeValue> item) {
        return new AuditEvent(
                required(item, "eventId"),
                required(item, "transferId"),
                EventType.valueOf(required(item, "eventType")),
                required(item, "actorId"),
                required(item, "actorRole"),
                required(item, "previousStatus"),
                required(item, "newStatus"),
                blankToNull(str(item, "notes")),
                required(item, "prevEventHash"),
                required(item, "currentHash"),
                required(item, "timestamp"),
                required(item, "SK"));
    }

    private Gate toGate(Map<String, AttributeValue> item) {
        return new Gate(
                required(item, "transferId"),
                GateType.valueOf(required(item, "gateType")),
                required(item, "slot"),
                required(item, "taskToken"),
                Role.valueOf(required(item, "requiredRole")),
                GateStatus.valueOf(required(item, "status")),
                str(item, "resolvedBy"),
                str(item, "resolvedAt"),
                blankToNull(str(item, "notes")));
    }

    private VendorProfile toVendor(Map<String, AttributeValue> item) {
        boolean active = item.get("active") == null || Boolean.TRUE.equals(item.get("active").bool());
        return new VendorProfile(
                required(item, "vendorId"),
                required(item, "legalName"),
                required(item, "verifiedRoutingNumber"),
                required(item, "verifiedAccountHash"),
                required(item, "demoAccountNumber"),
                required(item, "verifiedCallbackPhone"),
                required(item, "callbackContactName"),
                required(item, "lastVerifiedAt"),
                active);
    }

    private static Map<String, AttributeValue> metadataKey(String transferId) {
        return key(pk(transferId), "METADATA");
    }

    private static String pk(String transferId) {
        return "TRANSFER#" + transferId;
    }

    private static Map<String, AttributeValue> key(String pk, String sk) {
        return Map.of("PK", s(pk), "SK", s(sk));
    }

    private static void putIfPresent(Map<String, AttributeValue> item, String name, String value) {
        if (value != null && !value.isBlank()) {
            item.put(name, s(value));
        }
    }

    private static AttributeValue stringList(List<String> values) {
        return AttributeValue.fromL(values.stream().map(DynamoWireApprovalRepository::s).toList());
    }

    private static List<String> strings(AttributeValue value) {
        if (value == null || value.l() == null) {
            return List.of();
        }
        return value.l().stream().map(AttributeValue::s).toList();
    }

    private static String required(Map<String, AttributeValue> item, String name) {
        String value = str(item, name);
        if (value == null) {
            throw new IllegalStateException("Item is missing " + name + ".");
        }
        return value;
    }

    private static String str(Map<String, AttributeValue> item, String name) {
        AttributeValue value = item.get(name);
        if (value == null) {
            return null;
        }
        if (value.s() != null) {
            return value.s();
        }
        if (value.n() != null) {
            return value.n();
        }
        return null;
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static AttributeValue s(String value) {
        return AttributeValue.fromS(value);
    }

    private static AttributeValue n(long value) {
        return AttributeValue.fromN(Long.toString(value));
    }

    private static AttributeValue n(BigDecimal value) {
        return AttributeValue.fromN(value.toPlainString());
    }
}

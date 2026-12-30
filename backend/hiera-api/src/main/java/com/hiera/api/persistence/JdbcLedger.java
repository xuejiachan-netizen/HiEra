package com.hiera.api.persistence;

import com.hiera.ledger.Ledger;
import com.hiera.ledger.LedgerEvent;
import com.hiera.ledger.LedgerEventType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public class JdbcLedger implements Ledger {

    private static final String GENESIS = "0".repeat(64);
    private static final long LEDGER_LOCK_KEY = 731_952_026_2026L;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public JdbcLedger(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    private final RowMapper<LedgerEvent> mapper = (rs, n) -> new LedgerEvent(
            rs.getLong("sequence"), rs.getString("payment_id"), rs.getString("tenant_id"),
            LedgerEventType.valueOf(rs.getString("type")),
            rs.getObject("occurred_at", java.time.OffsetDateTime.class).toInstant(),
            parseJsonObject(rs.getString("attributes")), rs.getString("previous_hash"), rs.getString("hash"));

    /** Parser for flat string->string JSON objects (including normalized jsonb whitespace). */
    static Map<String, String> parseJsonObject(String json) {
        Map<String, String> out = new HashMap<>();
        if (json == null || json.isBlank() || json.equals("{}")) return out;
        int i = 0, len = json.length();
        while (i < len) {
            while (i < len && json.charAt(i) != '"') i++;
            if (i >= len) break;
            int keyStart = i;
            StringBuilder key = parseJsonString(json, i);
            i = keyStart + key.length() + 2;
            while (i < len && Character.isWhitespace(json.charAt(i))) i++;
            while (i < len && Character.isWhitespace(json.charAt(i))) i++;
            if (i >= len || json.charAt(i) != ':') break;
            i++;
            while (i < len && Character.isWhitespace(json.charAt(i))) i++;
            if (i >= len || json.charAt(i) != '"') break;
            int valStart = i;
            StringBuilder val = parseJsonString(json, i);
            out.put(key.toString(), val.toString());
            i = valStart + val.length() + 2;
            while (i < len && json.charAt(i) != ',') i++;
            if (i < len) i++;
        }
        return out;
    }

    private static StringBuilder parseJsonString(String s, int start) {
        StringBuilder sb = new StringBuilder();
        int i = start + 1;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char nxt = s.charAt(i + 1);
                sb.append(switch (nxt) {
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    default -> nxt;
                });
                i += 2;
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb;
    }

    @Override
    public LedgerEvent append(String paymentId, String tenantId, LedgerEventType type, Map<String, String> attributes) {
        // Serialises sequence allocation, previous-hash lookup and insert across all application instances.
        jdbc.execute("SELECT pg_advisory_xact_lock(" + LEDGER_LOCK_KEY + ")");
        Long next = jdbc.queryForObject("SELECT nextval('ledger_event_seq')", Long.class);
        String prev = jdbc.query("SELECT hash FROM ledger_events ORDER BY sequence DESC LIMIT 1",
                (rs, n) -> rs.getString(1)).stream().findFirst().orElse(GENESIS);
        LedgerEvent event = LedgerEvent.create(next == null ? 0 : next, paymentId, tenantId, type,
                clock.instant(), new TreeMap<>(attributes), prev);
        jdbc.update("""
                INSERT INTO ledger_events (sequence, payment_id, tenant_id, type, occurred_at,
                    attributes, previous_hash, hash)
                VALUES (?, ?, ?, ?, ?, ?::jsonb, ?, ?)
                """,
                event.sequence(), event.paymentId(), event.tenantId(), event.type().name(),
                Timestamp.from(event.occurredAt()), toJson(event.attributes()), event.previousHash(), event.hash());
        return event;
    }

    private static String toJson(Map<String, String> attrs) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> e : new TreeMap<>(attrs).entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(escape(e.getKey())).append("\":\"").append(escape(e.getValue())).append('"');
        }
        return sb.append('}').toString();
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }

    @Override
    public List<LedgerEvent> eventsFor(String paymentId) {
        return jdbc.query("SELECT * FROM ledger_events WHERE payment_id = ? ORDER BY sequence", mapper, paymentId);
    }

    @Override
    public Optional<LedgerEvent> lastEvent() {
        return jdbc.query("SELECT * FROM ledger_events ORDER BY sequence DESC LIMIT 1", mapper).stream().findFirst();
    }

    @Override
    public boolean verifyChain() {
        List<LedgerEvent> all = jdbc.query("SELECT * FROM ledger_events ORDER BY sequence", mapper);
        String prev = GENESIS;
        for (LedgerEvent e : all) {
            if (!e.isIntact() || !e.previousHash().equals(prev)) return false;
            prev = e.hash();
        }
        return true;
    }
}

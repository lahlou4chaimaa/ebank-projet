package org.lahlou.net.analyticsservice.streams;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Materialized;
import org.lahlou.net.analyticsservice.config.KafkaTopicsConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Topologie Kafka Streams :
 *   bank-operations (JSON) --> clé "compte#jour" --> agrégation "nb|débits|crédits" dans le state store "account-stats".
 *
 * Les événements sont produits par ebank-service avec un format JSON plat connu,
 * on les lit donc avec une petite extraction par regex (pas de dépendance JSON).
 */
@Component
public class OperationsTopology {

    public static final String STORE = "account-stats";

    @Autowired
    public void build(StreamsBuilder builder) {
        KStream<String, String> operations = builder.stream(
                KafkaTopicsConfig.OPERATIONS_TOPIC, Consumed.with(Serdes.String(), Serdes.String()));

        operations
                .filter((k, v) -> v != null && field(v, "accountId") != null)
                // clé = compte # période (jour, UTC) ; valeur = "TYPE;montant"
                .map((k, v) -> {
                    String period = field(v, "timestamp").substring(0, 10);
                    return org.apache.kafka.streams.KeyValue.pair(
                            field(v, "accountId") + "#" + period,
                            field(v, "type") + ";" + field(v, "amount"));
                })
                .groupByKey(Grouped.with(Serdes.String(), Serdes.String()))
                .aggregate(
                        () -> "0|0.0|0.0",
                        (key, value, agg) -> {
                            String[] a = agg.split("\\|");
                            long count = Long.parseLong(a[0]) + 1;
                            double debit = Double.parseDouble(a[1]);
                            double credit = Double.parseDouble(a[2]);
                            String[] v = value.split(";");
                            double amount = Double.parseDouble(v[1]);
                            if ("DEBIT".equals(v[0])) debit += amount; else credit += amount;
                            return count + "|" + debit + "|" + credit;
                        },
                        Materialized.<String, String, org.apache.kafka.streams.state.KeyValueStore<org.apache.kafka.common.utils.Bytes, byte[]>>as(STORE)
                                .withKeySerde(Serdes.String())
                                .withValueSerde(Serdes.String()));
    }

    static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"?([^\",}]+)\"?").matcher(json);
        return m.find() ? m.group(1) : null;
    }
}

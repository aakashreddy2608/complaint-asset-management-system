package com.example.demo.web;

import com.example.demo.dto.NameCountResponse;
import com.example.demo.dto.TicketTrendPointResponse;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds Chart.js JSON config strings for PrimeFaces 15's &lt;p:chart&gt;, which takes a raw JSON
 * {@code value} rather than a typed model class (there is no BarChartModel/PieChartModel API in
 * this PrimeFaces version). Shared by AdminAnalyticsBean and SupervisorAnalyticsBean so the same
 * chart-building logic isn't duplicated between them.
 */
final class ChartJsonSupport {

    private static final List<String> PALETTE = List.of(
            "#42A5F5", "#66BB6A", "#FFA726", "#EF5350", "#AB47BC", "#26A69A", "#8D6E63", "#78909C");

    private static final ObjectMapper JSON = new ObjectMapper();

    private ChartJsonSupport() {
    }

    static String barChartJson(List<NameCountResponse> buckets) {
        List<String> labels = new ArrayList<>();
        List<Long> values = new ArrayList<>();
        for (NameCountResponse bucket : buckets) {
            labels.add(bucket.getName());
            values.add(bucket.getCount());
        }

        Map<String, Object> dataset = new LinkedHashMap<>();
        dataset.put("label", "Tickets");
        dataset.put("data", values);
        dataset.put("backgroundColor", colorsFor(buckets.size()));

        return toJson("bar", labels, dataset);
    }

    static String pieChartJson(List<NameCountResponse> buckets) {
        List<String> labels = new ArrayList<>();
        List<Long> values = new ArrayList<>();
        for (NameCountResponse bucket : buckets) {
            labels.add(bucket.getName());
            values.add(bucket.getCount());
        }

        Map<String, Object> dataset = new LinkedHashMap<>();
        dataset.put("data", values);
        dataset.put("backgroundColor", colorsFor(buckets.size()));

        return toJson("pie", labels, dataset);
    }

    static String lineChartJson(List<TicketTrendPointResponse> points) {
        List<String> labels = new ArrayList<>();
        List<Long> values = new ArrayList<>();
        for (TicketTrendPointResponse point : points) {
            labels.add(point.getLabel());
            values.add(point.getCount());
        }

        Map<String, Object> dataset = new LinkedHashMap<>();
        dataset.put("label", "Tickets Created");
        dataset.put("data", values);
        dataset.put("fill", false);
        dataset.put("borderColor", "#42A5F5");
        dataset.put("tension", 0.25);

        return toJson("line", labels, dataset);
    }

    private static String toJson(String type, List<String> labels, Map<String, Object> dataset) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("labels", labels);
        data.put("datasets", List.of(dataset));

        Map<String, Object> config = new LinkedHashMap<>();
        config.put("type", type);
        config.put("data", data);
        return JSON.writeValueAsString(config);
    }

    private static List<String> colorsFor(int count) {
        List<String> colors = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            colors.add(PALETTE.get(i % PALETTE.size()));
        }
        return colors;
    }
}

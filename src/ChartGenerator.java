import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.List;

public class ChartGenerator {

    static class Row {
        String dataType;
        int size;
        String listType;
        long[] metrics = new long[8];
    }

    private static final String[] METRIC_TITLES = {
            "Sequential Traversal (Full Pass)",
            "Random Access (get by index)",
            "Insertion at Beginning (index 0)",
            "Insertion at Middle (index N/2)",
            "Insertion at End (append)",
            "Deletion at Beginning (index 0)",
            "Deletion at Middle (index N/2)",
            "Deletion at End (index N-1)"
    };

    private static final String[] METRIC_SLUGS = {
            "traversal", "random_get", "insert_begin", "insert_mid",
            "insert_end", "delete_begin", "delete_mid", "delete_end"
    };

    private static final String[] LIST_TYPES = {
            "MyArrayList", "JavaArrayList", "MyLinkedList", "JavaLinkedList"
    };

    private static final Map<String, Color> COLORS = Map.of(
            "MyArrayList", new Color(31, 119, 180),
            "JavaArrayList", new Color(44, 160, 44),
            "MyLinkedList", new Color(214, 39, 40),
            "JavaLinkedList", new Color(255, 127, 14)
    );

    public static void main(String[] args) throws IOException {
        List<Row> rows = loadCsv("benchmark_results.csv");
        new File("charts").mkdirs();

        for (String dtype : new String[]{"Integer", "Double"}) {
            for (int m = 0; m < 8; m++) {
                String filename = "charts/" + dtype.toLowerCase() + "_" + METRIC_SLUGS[m] + ".png";
                renderChart(rows, dtype, m, METRIC_TITLES[m] + " (" + dtype + ")", filename);
            }
        }
        System.out.println("Successfully generated 16 high-resolution PNG charts inside 'charts/'!");
    }

    private static List<Row> loadCsv(String path) throws IOException {
        List<Row> list = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            br.readLine(); // skip header
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split(",");
                Row r = new Row();
                r.dataType = parts[0].trim();
                r.size = Integer.parseInt(parts[1].trim());
                r.listType = parts[2].trim();
                for (int i = 0; i < 8; i++) {
                    r.metrics[i] = Long.parseLong(parts[3 + i].trim());
                }
                list.add(r);
            }
        }
        return list;
    }

    private static void renderChart(List<Row> allRows, String dtype, int metricIdx, String title, String outPath) throws IOException {
        int width = 1200;
        int height = 750;
        int padLeft = 130, padRight = 60, padTop = 90, padBottom = 130;
        int plotW = width - padLeft - padRight;
        int plotH = height - padTop - padBottom;

        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Background
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);

        // Filter rows by data type
        List<Row> sub = new ArrayList<>();
        long maxVal = 1;
        for (Row r : allRows) {
            if (r.dataType.equalsIgnoreCase(dtype)) {
                sub.add(r);
                if (r.metrics[metricIdx] > maxVal) {
                    maxVal = r.metrics[metricIdx];
                }
            }
        }
        long yMax = (long) Math.ceil(maxVal * 1.12);
        int[] sizes = {10_000, 50_000, 100_000, 300_000, 500_000};

        // Gridlines & Y-axis labels
        g.setFont(new Font("SansSerif", Font.PLAIN, 16));
        int yTicks = 5;
        for (int i = 0; i <= yTicks; i++) {
            int y = padTop + plotH - (i * plotH / yTicks);
            g.setColor(new Color(230, 230, 230));
            g.drawLine(padLeft, y, padLeft + plotW, y);

            long tickVal = yMax * i / yTicks;
            String label = String.format("%,d", tickVal);
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Color.DARK_GRAY);
            g.drawString(label, padLeft - fm.stringWidth(label) - 12, y + 5);
        }

        // X-axis ticks & labels
        for (int s : sizes) {
            int x = padLeft + (int) ((s / 500_000.0) * plotW);
            g.setColor(new Color(230, 230, 230));
            g.drawLine(x, padTop, x, padTop + plotH);

            String label = (s / 1000) + "k";
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Color.DARK_GRAY);
            g.drawString(label, x - fm.stringWidth(label) / 2, padTop + plotH + 28);
        }

        // Axes borders
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(2f));
        g.drawRect(padLeft, padTop, plotW, plotH);

        // Title & Axis titles
        g.setFont(new Font("SansSerif", Font.BOLD, 24));
        FontMetrics titleFm = g.getFontMetrics();
        g.drawString(title, (width - titleFm.stringWidth(title)) / 2, 48);

        g.setFont(new Font("SansSerif", Font.BOLD, 18));
        String xLabel = "Input Size (N)";
        g.drawString(xLabel, padLeft + (plotW - g.getFontMetrics().stringWidth(xLabel)) / 2, padTop + plotH + 65);

        Graphics2D g2 = (Graphics2D) g.create();
        g2.rotate(-Math.PI / 2);
        String yLabel = "Average Runtime (nanoseconds)";
        g2.drawString(yLabel, -(padTop + (plotH + g2.getFontMetrics().stringWidth(yLabel)) / 2), 34);
        g2.dispose();

        // Plot series lines & points
        g.setStroke(new BasicStroke(3.2f));
        for (String listType : LIST_TYPES) {
            Color c = COLORS.get(listType);
            g.setColor(c);
            List<Point> pts = new ArrayList<>();
            for (int s : sizes) {
                for (Row r : sub) {
                    if (r.listType.equals(listType) && r.size == s) {
                        int x = padLeft + (int) ((s / 500_000.0) * plotW);
                        int y = padTop + plotH - (int) ((r.metrics[metricIdx] / (double) yMax) * plotH);
                        pts.add(new Point(x, y));
                    }
                }
            }
            for (int i = 0; i < pts.size() - 1; i++) {
                g.drawLine(pts.get(i).x, pts.get(i).y, pts.get(i + 1).x, pts.get(i + 1).y);
            }
            for (Point p : pts) {
                g.fillOval(p.x - 6, p.y - 6, 12, 12);
            }
        }

        // Legend at bottom
        int legendX = padLeft + 40;
        int legendY = height - 32;
        g.setFont(new Font("SansSerif", Font.BOLD, 17));
        for (String listType : LIST_TYPES) {
            g.setColor(COLORS.get(listType));
            g.fillRect(legendX, legendY - 14, 22, 14);
            g.setColor(Color.BLACK);
            g.drawString(listType, legendX + 30, legendY);
            legendX += 245;
        }

        g.dispose();
        ImageIO.write(img, "png", new File(outPath));
    }
}

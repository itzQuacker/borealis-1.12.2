package borealis.client.module.misc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.minecraft.client.Minecraft;

/**
 * What the auction flipper has learned about the market over time.
 *
 * Every full AH scan records, per item, the cheapest price, how many were
 * listed and how many "likely sold" (the cheapest listing vanished and the
 * price went up). Scans are grouped into 5-minute buckets and kept for 6
 * hours, so after a couple of hours of AFK studying it knows each item's
 * usual price, its normal low/high range, whether it's trending up or down,
 * and how often it actually sells.
 */
public final class MarketStudy {

	public static final long BUCKET_MS = 5 * 60 * 1000L;
	private static final int MAX_BUCKETS = 72; // 6 hours
	private static final int MAX_ITEMS = 400;

	/** One 5-minute slice of an item's market. */
	static final class Bucket {
		long start;
		double low = Double.MAX_VALUE, sumLow;
		int scans, listings, sold;
		double soldSum;
	}

	/** What we can say about an item. */
	public static final class Stats {
		public double fair, low, high, trendPct, salesPerHour, current;
		public int buckets;
		public double hours;
	}

	private final Map<String, List<Bucket>> history = new HashMap<String, List<Bucket>>();
	private final Map<String, Long> lastSeen = new HashMap<String, Long>();
	/** Previous scan: cheapest price per item and the id of that cheapest listing. */
	private Map<String, Double> prevLow = new HashMap<String, Double>();
	private Map<String, String> prevLowId = new HashMap<String, String>();
	private boolean dirty;
	private long lastSave;

	// ---- recording ----------------------------------------------------------------------

	/**
	 * Records one complete scan. {@code lows}: cheapest per-item price per item,
	 * {@code lowIds}: identity of that cheapest listing, {@code counts}: listings per item,
	 * {@code ids}: every listing id seen this scan.
	 */
	public void record(Map<String, Double> lows, Map<String, String> lowIds, Map<String, Integer> counts,
			java.util.Set<String> ids) {
		long now = System.currentTimeMillis();
		long start = now - now % BUCKET_MS;
		for (Map.Entry<String, Double> e : lows.entrySet()) {
			String key = e.getKey();
			double low = e.getValue();
			Bucket b = bucket(key, start);
			b.low = Math.min(b.low, low);
			b.sumLow += low;
			b.scans++;
			b.listings = Math.max(b.listings, counts.containsKey(key) ? counts.get(key) : 0);
			// the cheapest listing from last scan is gone and the price went up: it probably sold
			String prevId = prevLowId.get(key);
			Double prev = prevLow.get(key);
			if (prevId != null && prev != null && !ids.contains(prevId) && low > prev * 1.001) {
				b.sold++;
				b.soldSum += prev;
			}
			lastSeen.put(key, now);
		}
		prevLow = new HashMap<String, Double>(lows);
		prevLowId = new HashMap<String, String>(lowIds);
		trimItems();
		dirty = true;
	}

	private Bucket bucket(String key, long start) {
		List<Bucket> list = history.get(key);
		if (list == null) {
			list = new ArrayList<Bucket>();
			history.put(key, list);
		}
		Bucket last = list.isEmpty() ? null : list.get(list.size() - 1);
		if (last != null && last.start == start) return last;
		Bucket b = new Bucket();
		b.start = start;
		list.add(b);
		while (list.size() > MAX_BUCKETS) list.remove(0);
		return b;
	}

	private void trimItems() {
		if (history.size() <= MAX_ITEMS) return;
		String oldest = null;
		long t = Long.MAX_VALUE;
		for (Map.Entry<String, Long> e : lastSeen.entrySet()) {
			if (e.getValue() < t) {
				t = e.getValue();
				oldest = e.getKey();
			}
		}
		if (oldest != null) {
			history.remove(oldest);
			lastSeen.remove(oldest);
		}
	}

	// ---- learning -----------------------------------------------------------------------

	/** Stats for an item, or null if we haven't watched it long enough (30 min). */
	public Stats stats(String key) {
		List<Bucket> list = history.get(key);
		if (list == null || list.size() < 6) return null;
		List<Double> avgLows = new ArrayList<Double>();
		int sold = 0;
		for (Bucket b : list) {
			if (b.scans > 0) avgLows.add(b.sumLow / b.scans);
			sold += b.sold;
		}
		if (avgLows.size() < 6) return null;
		List<Double> sorted = new ArrayList<Double>(avgLows);
		Collections.sort(sorted);
		Stats s = new Stats();
		s.buckets = avgLows.size();
		s.fair = pct(sorted, 0.5);
		s.low = pct(sorted, 0.2);
		s.high = pct(sorted, 0.8);
		int n = Math.min(3, avgLows.size() / 3);
		double first = 0, last = 0;
		for (int i = 0; i < n; i++) {
			first += avgLows.get(i);
			last += avgLows.get(avgLows.size() - 1 - i);
		}
		s.trendPct = s.fair > 0 ? (last - first) / n / s.fair * 100 : 0;
		s.hours = (list.get(list.size() - 1).start - list.get(0).start + BUCKET_MS) / 3600000.0;
		s.salesPerHour = sold / Math.max(0.25, s.hours);
		Double cur = prevLow.get(key);
		s.current = cur == null ? avgLows.get(avgLows.size() - 1) : cur;
		return s;
	}

	private static double pct(List<Double> sorted, double p) {
		int i = (int) Math.round((sorted.size() - 1) * p);
		return sorted.get(Math.max(0, Math.min(sorted.size() - 1, i)));
	}

	/** Items ranked by how good they look to flip (sell often, prices swing). */
	public List<String> ranked() {
		List<String> keys = new ArrayList<String>();
		final Map<String, Double> score = new HashMap<String, Double>();
		for (String k : history.keySet()) {
			Stats s = stats(k);
			if (s == null || s.fair <= 0) continue;
			keys.add(k);
			double spread = Math.max(0, (s.high - s.low) / s.fair);
			score.put(k, s.salesPerHour * (0.2 + spread) * Math.log10(10 + s.fair));
		}
		Collections.sort(keys, new java.util.Comparator<String>() {
			public int compare(String a, String b) {
				return Double.compare(score.get(b), score.get(a));
			}
		});
		return keys;
	}

	public int itemsTracked() {
		return history.size();
	}

	public void clear() {
		history.clear();
		lastSeen.clear();
		prevLow.clear();
		prevLowId.clear();
		dirty = true;
		save(true);
	}

	// ---- saving (own file: it's too big for the main config) --------------------------------

	private static VFile2 file() {
		return new VFile2(Minecraft.mcDataDir, "borealis-market.txt");
	}

	/** Writes at most every 5 minutes unless forced. */
	public void save(boolean force) {
		if (!dirty || !force && System.currentTimeMillis() - lastSave < 5 * 60 * 1000L) return;
		lastSave = System.currentTimeMillis();
		dirty = false;
		StringBuilder sb = new StringBuilder();
		for (Map.Entry<String, List<Bucket>> e : history.entrySet()) {
			sb.append(e.getKey().replace("\n", " ").replace("\t", " "));
			for (Bucket b : e.getValue()) {
				sb.append('\t').append(b.start / 1000).append(',').append(round(b.low)).append(',').append(round(b.sumLow))
						.append(',').append(b.scans).append(',').append(b.listings).append(',').append(b.sold).append(',')
						.append(round(b.soldSum));
			}
			sb.append('\n');
		}
		try {
			file().setAllChars(sb.toString());
		} catch (Throwable t) {
			System.err.println("[Borealis] Could not save market study: " + t);
		}
	}

	private static String round(double v) {
		if (v == Double.MAX_VALUE) return "0";
		return String.valueOf(Math.round(v * 100) / 100.0);
	}

	public void load() {
		String text;
		try {
			VFile2 f = file();
			if (!f.exists()) return;
			text = f.getAllChars();
		} catch (Throwable t) {
			return;
		}
		if (text == null) return;
		history.clear();
		long cutoff = System.currentTimeMillis() - 3 * 24 * 3600 * 1000L; // keep a study for up to 3 days
		for (String line : text.split("\n")) {
			String[] parts = line.split("\t");
			if (parts.length < 2) continue;
			List<Bucket> list = new ArrayList<Bucket>();
			for (int i = 1; i < parts.length; i++) {
				String[] v = parts[i].split(",");
				if (v.length < 7) continue;
				try {
					Bucket b = new Bucket();
					b.start = Long.parseLong(v[0]) * 1000;
					if (b.start < cutoff) continue;
					b.low = Double.parseDouble(v[1]);
					b.sumLow = Double.parseDouble(v[2]);
					b.scans = Integer.parseInt(v[3]);
					b.listings = Integer.parseInt(v[4]);
					b.sold = Integer.parseInt(v[5]);
					b.soldSum = Double.parseDouble(v[6]);
					list.add(b);
				} catch (RuntimeException ignored) {
				}
			}
			if (!list.isEmpty()) {
				history.put(parts[0], list);
				lastSeen.put(parts[0], list.get(list.size() - 1).start);
			}
		}
	}
}

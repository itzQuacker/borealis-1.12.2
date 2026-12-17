package borealis.client.replay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/** An event marker on a replay's timeline (M while recording or watching). */
public final class Marker {

	public double ms;
	public String name;

	public Marker(double ms, String name) {
		this.ms = ms;
		this.name = name == null ? "" : name;
	}

	public String label() {
		return name.isEmpty() ? "Marker at " + ReplayController.time(ms) : name;
	}

	public static List<Marker> read(JSONObject meta) {
		List<Marker> out = new ArrayList<Marker>();
		JSONArray a = meta == null ? null : meta.optJSONArray("markers");
		if (a != null) for (int i = 0; i < a.length(); i++) {
			JSONObject o = a.optJSONObject(i);
			if (o != null) out.add(new Marker(o.optDouble("ms"), o.optString("name", "")));
		}
		Collections.sort(out, (x, y) -> Double.compare(x.ms, y.ms));
		return out;
	}

	public static JSONArray write(List<Marker> markers) {
		JSONArray a = new JSONArray();
		for (Marker m : markers) {
			JSONObject o = new JSONObject();
			o.put("ms", Math.round(m.ms));
			o.put("name", m.name);
			a.put(o);
		}
		return a;
	}
}

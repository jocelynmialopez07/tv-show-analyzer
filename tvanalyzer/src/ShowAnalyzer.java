import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Scanner;
import org.json.JSONArray;
import org.json.JSONObject;

public class ShowAnalyzer {

    public static void main(String[] args) throws IOException, InterruptedException {
        // 1. Get input from the user
        Scanner in = new Scanner(System.in);
        System.out.print("Enter a TV show name: ");
        String showName = in.nextLine().trim();

        // 2. Use the input to get the show's ID, then its episodes
        int showId = getShowId(showName);
        if (showId == -1) {
            System.out.println("Show not found.");
            return;
        }
        JSONArray episodes = getEpisodes(showId);
        if (episodes == null || episodes.length() == 0) {
            System.out.println("No episode data found.");
            return;
        }

        // 3. Turn the JSON into plain Java arrays
        int[] seasons = getSeasons(episodes);
        String[] titles = getTitles(episodes);
        double[] ratings = getRatings(episodes);

        // 4. Analyze the data and print the report
        printReport(showName, seasons, titles, ratings);
    }

    // Sends a request to the URL. Returns the response text, or null if the code isn't 200.
    public static String fetchJson(String url) throws IOException, InterruptedException {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 200) {
            return response.body();
        }
        return null;
    }

    // Searches TV Maze for the show name and returns its "id", or -1 if not found.
    public static int getShowId(String showName) throws IOException, InterruptedException {
        String url = "https://api.tvmaze.com/singlesearch/shows?q=" + showName.replace(" ", "+");
        String text = fetchJson(url);
        if (text == null) {
            return -1;
        }
        JSONObject show = new JSONObject(text);
        return show.getInt("id");
    }

    // Gets the list of episodes for a show ID.
    public static JSONArray getEpisodes(int showId) throws IOException, InterruptedException {
        String text = fetchJson("https://api.tvmaze.com/shows/" + showId + "/episodes");
        if (text == null) {
            return null;
        }
        return new JSONArray(text);
    }

    // Parsing: pulls the "season" key out of every episode into an int array.
    public static int[] getSeasons(JSONArray episodes) {
        int[] seasons = new int[episodes.length()];
        for (int i = 0; i < episodes.length(); i++) {
            JSONObject episode = episodes.getJSONObject(i);
            seasons[i] = episode.getInt("season");
        }
        return seasons;
    }

    // Parsing: pulls the "name" key out of every episode into a String array.
    public static String[] getTitles(JSONArray episodes) {
        String[] titles = new String[episodes.length()];
        for (int i = 0; i < episodes.length(); i++) {
            JSONObject episode = episodes.getJSONObject(i);
            titles[i] = episode.getString("name");
        }
        return titles;
    }

    // Parsing: pulls "rating" to "average" out of every episode into a double array
    // An episode with no rating gets -1.0 so we know to skip it later
    public static double[] getRatings(JSONArray episodes) {
        double[] ratings = new double[episodes.length()];
        for (int i = 0; i < episodes.length(); i++) {
            JSONObject episode = episodes.getJSONObject(i);
            JSONObject rating = episode.getJSONObject("rating");
            if (rating.isNull("average")) {
                ratings[i] = -1.0;
            } else {
                ratings[i] = rating.getDouble("average");
            }
        }
        return ratings;
    }

    // Returns the average rating of one season. Returns -1.0 if that season has no ratings.
    public static double averageForSeason(int[] seasons, double[] ratings, int season) {
        double total = 0;
        int count = 0;
        for (int i = 0; i < seasons.length; i++) {
            if (seasons[i] == season && ratings[i] >= 0) {
                total = total + ratings[i];
                count = count + 1;
            }
        }
        if (count == 0) {
            return -1.0;
        }
        return total / count;
    }

    // Returns the position of the highest rating, or -1 if nothing is rated.
    public static int findBestIndex(double[] ratings) {
        int best = -1;
        for (int i = 0; i < ratings.length; i++) {
            if (ratings[i] >= 0) {
                if (best == -1 || ratings[i] > ratings[best]) {
                    best = i;
                }
            }
        }
        return best;
    }

    // Returns the position of the lowest rating, or -1 if nothing is rated.
    public static int findWorstIndex(double[] ratings) {
        int worst = -1;
        for (int i = 0; i < ratings.length; i++) {
            if (ratings[i] >= 0) {
                if (worst == -1 || ratings[i] < ratings[worst]) {
                    worst = i;
                }
            }
        }
        return worst;
    }

    // Prints the final report using the other methods.
    public static void printReport(String showName, int[] seasons, String[] titles, double[] ratings) {
        System.out.println();
        System.out.println("=== Performance report: " + showName + " ===");

        // Find the highest season number so we know how many seasons to loop through
        int lastSeason = 0;
        for (int i = 0; i < seasons.length; i++) {
            if (seasons[i] > lastSeason) {
                lastSeason = seasons[i];
            }
        }

        System.out.println("Average rating by season:");
        for (int s = 1; s <= lastSeason; s++) {
            double avg = averageForSeason(seasons, ratings, s);
            if (avg >= 0) {
                System.out.printf("  Season %d: %.2f%n", s, avg);
            }
        }

        int best = findBestIndex(ratings);
        int worst = findWorstIndex(ratings);
        if (best == -1) {
            System.out.println("No ratings are available for this show.");
            return;
        }
        System.out.printf("Best episode: \"%s\" (Season %d) - %.1f%n", titles[best], seasons[best], ratings[best]);
        System.out.printf("Worst episode: \"%s\" (Season %d) - %.1f%n", titles[worst], seasons[worst], ratings[worst]);
    }
}
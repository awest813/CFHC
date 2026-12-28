package antdroid.cfbcoach;

import androidx.recyclerview.widget.RecyclerView;

import simulation.Team;
import ui.TeamHome;

final class HomeScreenController {

    private HomeScreenController() {
    }

    static void show(MainActivity activity, RecyclerView mainList, Team currentTeam, Team userTeam) {
        mainList.setAdapter(new TeamHome(activity, currentTeam, currentTeam == userTeam));
    }
}

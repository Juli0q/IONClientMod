package de.ionnetwork.client.hud;

/**
 * What the scoreboard mixins add to a team and to an objective: text the server sent on
 * {@link de.ionnetwork.client.IonBoardProtocol#CHANNEL} that stands in for the cut text of the
 * scoreboard packet. It is forgotten as soon as a packet sets the team's or objective's own text
 * again, and goes with the team or objective when that is removed.
 */
public interface IonBoardText {

    /** For a team its prefix and suffix; for an objective its title and null. */
    void ionclient$boardText(String first, String second);

    /** Whether text from the channel is standing in at the moment. */
    boolean ionclient$hasBoardText();
}

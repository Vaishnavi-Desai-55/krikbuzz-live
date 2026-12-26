package com.krikbuzz.live.entity;

import jakarta.persistence.*;

/** Live state of a match. The row is locked while a ball is bowled or a prediction is taken. */
@Entity
@Table(name = "matches")
public class Match {
    @Id @Column(length = 40)
    private String id;
    private String name;
    private String teamA;
    private String teamB;
    private int cycle = 1;          // the demo loops; each loop is a new game
    private int innings = 1;
    private int overNo = 1;
    private int ballsInOver;        // all deliveries, including wides and no-balls
    private int legalInOver;
    private int runs;
    private int wickets;
    private int legalBalls;
    private int target;             // 0 during the first innings
    private int striker = 0;
    private int nonStriker = 1;
    private long lastSeq;

    protected Match() {}

    public Match(String id, String name, String teamA, String teamB) {
        this.id = id;
        this.name = name;
        this.teamA = teamA;
        this.teamB = teamB;
    }

    public long nextSeq() { return ++lastSeq; }

    public void addDelivery(int total, boolean wicket, boolean legal) {
        runs += total;
        ballsInOver++;
        if (wicket) wickets++;
        if (legal) {
            legalInOver++;
            legalBalls++;
        }
    }

    public void swapStrike() {
        int t = striker;
        striker = nonStriker;
        nonStriker = t;
    }

    public void newBatter() { striker = wickets + 1; }

    public void endOver() {
        overNo++;
        ballsInOver = 0;
        legalInOver = 0;
        swapStrike();
    }

    public void endInnings() {
        if (innings == 1) {
            target = runs + 1;
            innings = 2;
        } else {
            target = 0;
            innings = 1;
            cycle++;
        }
        overNo = 1;
        ballsInOver = legalInOver = runs = wickets = legalBalls = 0;
        striker = 0;
        nonStriker = 1;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getTeamA() { return teamA; }
    public String getTeamB() { return teamB; }
    public int getCycle() { return cycle; }
    public int getInnings() { return innings; }
    public int getOverNo() { return overNo; }
    public int getBallsInOver() { return ballsInOver; }
    public int getLegalInOver() { return legalInOver; }
    public int getRuns() { return runs; }
    public int getWickets() { return wickets; }
    public int getLegalBalls() { return legalBalls; }
    public int getTarget() { return target; }
    public int getStriker() { return striker; }
    public long getLastSeq() { return lastSeq; }
}

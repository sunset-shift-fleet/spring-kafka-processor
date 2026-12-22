package com.zen.lab.services.program.model;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.fail;

public class ModelCharacterizationTest {

    @Test
    public void enumsKeepDeclarationOrder() {
        assertThat(SportType.values()).containsExactly(SportType.FOOTBALL, SportType.TENNIS, SportType.ICEHOCKEY);
        assertThat(RegionType.values()).containsExactly(RegionType.GERMANY, RegionType.USA, RegionType.ENGLAND,
                RegionType.CHAMPIONS_LEAGUE, RegionType.ATP);
        assertThat(BetMarketStatus.values()).containsExactly(BetMarketStatus.OPEN, BetMarketStatus.BLOCKED,
                BetMarketStatus.EVALUATED, BetMarketStatus.CANCELLED);
        assertThat(BetMarketType.values()).containsExactly(BetMarketType.STANDARD, BetMarketType.OVER_UNDER,
                BetMarketType.HANDICAP);
        assertThat(Provider.values()).containsExactly(Provider.BETRADAR, Provider.BETGENIUS, Provider.TIPICO);
        assertThat(Provider.valueOf("TIPICO")).isSameAs(Provider.TIPICO);
        assertThat(SportType.valueOf("TENNIS")).isSameAs(SportType.TENNIS);
    }

    @Test
    public void competitionTypeExposesAttributes() {
        assertThat(CompetitionType.values()).hasSize(10);
        assertThat(CompetitionType.BUNDESLIGA.getName()).isEqualTo("Bundesliga");
        assertThat(CompetitionType.BUNDESLIGA.getSportType()).isEqualTo(SportType.FOOTBALL);
        assertThat(CompetitionType.BUNDESLIGA.getRegionType()).isEqualTo(RegionType.GERMANY);
        assertThat(CompetitionType.SEASON_BET.getName()).isEqualTo("Season Bets");
        assertThat(CompetitionType.SEASON_BET.getRegionType()).isEqualTo(RegionType.CHAMPIONS_LEAGUE);
        assertThat(CompetitionType.DEL.getSportType()).isEqualTo(SportType.ICEHOCKEY);
        assertThat(CompetitionType.NHL.getRegionType()).isEqualTo(RegionType.USA);
        assertThat(CompetitionType.GRAND_SLAM.getSportType()).isEqualTo(SportType.TENNIS);
        assertThat(CompetitionType.GRAND_SLAM.getRegionType()).isEqualTo(RegionType.ATP);
        assertThat(CompetitionType.PREMIER_LEAGUE.getRegionType()).isEqualTo(RegionType.ENGLAND);
    }

    @Test
    public void groupBuilderAndToString() {
        Group parent = Group.builder().withId(1L).withName("root").build();
        Group group = Group.builder()
                .withId(2L)
                .withName("child")
                .fromParent(parent)
                .ofSportType(SportType.FOOTBALL)
                .inRegion(RegionType.GERMANY)
                .inCompetition(CompetitionType.BUNDESLIGA)
                .build();
        assertThat(group.getId()).isEqualTo(2L);
        assertThat(group.getName()).isEqualTo("child");
        assertThat(group.getParent()).isSameAs(parent);
        assertThat(group.getSportType()).isEqualTo(SportType.FOOTBALL);
        assertThat(parent.getParent()).isNull();
        assertThat(parent.getSportType()).isNull();
        assertThat(group.toString()).isEqualTo("Group{id=2, name='child', parent=Group{id=1, name='root', "
                + "parent=null, sportType=null, regionType=null, competitionType=null}, "
                + "sportType=FOOTBALL, regionType=GERMANY, competitionType=BUNDESLIGA}");
    }

    @Test
    public void eventBuilderDefaults() {
        Event event = Event.builder().build();
        assertThat(event.getMarketList()).isEmpty();
        assertThat(event.getHome()).isNull();
        assertThat(event.getAway()).isNull();
        assertThat(event.getGroup()).isNull();
        assertThat(event.getProvider()).isNull();
        assertThat(event.getSportType()).isNull();
        assertThat(event.getStartsAt()).isNull();
        assertThat(event.toString()).isEqualTo("Event{fixtureId=null, sportType=null, home='null', away='null', "
                + "marketList=[], group=null, provider=null, startsAt=null}");
    }

    @Test
    public void eventGetFixtureIdThrowsWhenUnset() {
        try {
            Event.builder().build().getFixtureId();
            fail("expected NullPointerException");
        } catch (NullPointerException expected) {
            // unboxing of null Long; no builder method sets fixtureId
        }
    }

    @Test
    public void eventBuilderSetsFields() {
        Instant start = Instant.parse("2020-01-02T03:04:05Z");
        Group group = Group.builder().withId(7L).withName("g").build();
        Event event = Event.builder()
                .ofSportType(SportType.TENNIS)
                .withParticipants("A", "B")
                .ofGroup(group)
                .fromProvider(Provider.BETGENIUS)
                .whichStartsAt(start)
                .withMarkets(Collections.<BetMarket>emptyList())
                .build();
        assertThat(event.getSportType()).isEqualTo(SportType.TENNIS);
        assertThat(event.getHome()).isEqualTo("A");
        assertThat(event.getAway()).isEqualTo("B");
        assertThat(event.getGroup()).isSameAs(group);
        assertThat(event.getProvider()).isEqualTo(Provider.BETGENIUS);
        assertThat(event.getStartsAt()).isEqualTo(start);
        assertThat(event.toString()).isEqualTo("Event{fixtureId=null, sportType=TENNIS, home='A', away='B', "
                + "marketList=[], group=" + group + ", provider=BETGENIUS, startsAt=2020-01-02T03:04:05Z}");
    }

    @Test
    public void withMarketsRegistersEventOnMarkets() {
        BetMarket m1 = BetMarket.builder().ofMarketType(BetMarketType.STANDARD).build();
        BetMarket m2 = BetMarket.builder().ofMarketType(BetMarketType.HANDICAP).build();
        Event event = Event.builder().withMarkets(Arrays.asList(m1, m2)).build();
        assertThat(event.getMarketList()).containsExactly(m1, m2);
        assertThat(m1.getEvent()).isSameAs(event);
        assertThat(m2.getEvent()).isSameAs(event);
    }

    @Test
    public void betMarketBuilderAndToString() {
        Event event = Event.builder().build();
        BetMarket market = BetMarket.builder()
                .ofMarketType(BetMarketType.OVER_UNDER)
                .withStatus(BetMarketStatus.BLOCKED)
                .forEvent(event)
                .build();
        assertThat(market.getBetMarketType()).isEqualTo(BetMarketType.OVER_UNDER);
        assertThat(market.getEvent()).isSameAs(event);
        assertThat(market.toString()).isEqualTo("BetMarket{betmarketId=null, betMarketType=OVER_UNDER, event="
                + event + ", betMarketStatus=BLOCKED}");
        BetMarket other = BetMarket.builder().build();
        assertThat(other.getEvent()).isNull();
        other.register(event);
        assertThat(other.getEvent()).isSameAs(event);
    }

    @Test
    public void betMarketGetIdThrowsWhenUnset() {
        try {
            BetMarket.builder().build().getBetmarketId();
            fail("expected NullPointerException");
        } catch (NullPointerException expected) {
            // unboxing of null Long
        }
    }

    @Test
    public void toStringOfEventWithMarketsOverflowsStack() {
        BetMarket market = BetMarket.builder().build();
        Event event = Event.builder().withMarkets(Collections.singletonList(market)).build();
        try {
            event.toString();
            fail("expected StackOverflowError");
        } catch (StackOverflowError expected) {
            // event -> marketList -> market -> event cycle
        }
    }

    @Test
    public void outcomeBuilderAndToString() {
        BetMarket market = BetMarket.builder().ofMarketType(BetMarketType.STANDARD)
                .withStatus(BetMarketStatus.OPEN).build();
        Outcome outcome = Outcome.builder()
                .forBetMarket(market)
                .withName("home")
                .withOdds(new BigDecimal("1.85"))
                .build();
        assertThat(outcome.toString()).isEqualTo("Outcome{outcomeId=null, betMarket=" + market
                + ", name='home', odds=1.85}");
    }

    @Test
    public void outcomeRandomOddsSetsSomeValue() {
        Outcome outcome = Outcome.builder().withRandomOdds(5.0).build();
        assertThat(outcome.toString()).doesNotContain("odds=null");
        assertThat(Outcome.builder().build().toString())
                .isEqualTo("Outcome{outcomeId=null, betMarket=null, name='null', odds=null}");
    }
}

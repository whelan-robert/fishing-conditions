package org.fishingconditions.data.local

import org.fishingconditions.domain.model.CompassArc
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.SpotRules
import org.fishingconditions.domain.model.WaterType

object SeedSpots {
    val defaults: List<FishingSpot> = listOf(
        // --- Puget Sound & Salish Sea (19 spots) ---
        FishingSpot(
            id = "puget-elliott-bay",
            name = "Seattle / Elliott Bay",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.602,
            longitude = -122.358,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9447130",
            noaaCurrentStationId = "PUG1501",
            rules = SpotRules(
                maxWindKnots = 14.0,
                exposedWindArcs = listOf(CompassArc(260, 330)),
                maxWaveFeet = 3.0,
                maxCurrentKnots = 2.5,
                warnWindAgainstTide = true
            ),
            notes = "Exposed to W/NW fetch across central sound; check Elliott Bay & West Point rips.",
            sortOrder = 1,
            isFavorite = true
        ),
        FishingSpot(
            id = "puget-point-wilson",
            name = "Admiralty Inlet / Point Wilson",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 48.144,
            longitude = -122.752,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9444900",
            noaaCurrentStationId = "PUG1625",
            rules = SpotRules(
                maxWindKnots = 14.0,
                exposedWindArcs = listOf(CompassArc(290, 30), CompassArc(150, 215)),
                maxWaveFeet = 3.5,
                maxCurrentKnots = 3.0,
                warnWindAgainstTide = true
            ),
            notes = "Strong ebb/flood currents at Admiralty Inlet; steep standing chop on opposing wind.",
            sortOrder = 2,
            isFavorite = true
        ),
        FishingSpot(
            id = "puget-point-defiance",
            name = "Tacoma Narrows / Point Defiance",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.306,
            longitude = -122.548,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9446484",
            noaaCurrentStationId = "PUG1524",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(170, 230)),
                maxWaveFeet = 3.0,
                maxCurrentKnots = 3.5,
                warnWindAgainstTide = true
            ),
            notes = "Target tide changes near Point Defiance & Dalco Passage.",
            sortOrder = 3,
            isFavorite = true
        ),
        FishingSpot(
            id = "puget-shilshole-jeff-head",
            name = "Shilshole Bay / Jefferson Head",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.703,
            longitude = -122.421,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9447130",
            noaaCurrentStationId = "PUG1501",
            rules = SpotRules(
                maxWindKnots = 14.0,
                exposedWindArcs = listOf(CompassArc(180, 225), CompassArc(320, 20)),
                maxWaveFeet = 3.0,
                maxCurrentKnots = 2.5,
                warnWindAgainstTide = true
            ),
            notes = "Classic central Sound chinook/coho bar between Shilshole and Jeff Head.",
            sortOrder = 4
        ),
        FishingSpot(
            id = "puget-edmonds-point-wells",
            name = "Edmonds / Point Wells",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.792,
            longitude = -122.399,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9447130",
            noaaCurrentStationId = "PUG1605",
            rules = SpotRules(
                maxWindKnots = 14.0,
                exposedWindArcs = listOf(CompassArc(190, 250), CompassArc(310, 15)),
                maxWaveFeet = 3.0,
                maxCurrentKnots = 2.5,
                warnWindAgainstTide = true
            ),
            notes = "Edmonds oil dock to Kingston ferry lane; sheltered from E winds.",
            sortOrder = 5
        ),
        FishingSpot(
            id = "puget-possession-bar",
            name = "Possession Bar / Possession Point",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.904,
            longitude = -122.383,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9447659",
            noaaCurrentStationId = "PUG1605",
            rules = SpotRules(
                maxWindKnots = 14.0,
                exposedWindArcs = listOf(CompassArc(130, 240)),
                maxWaveFeet = 3.5,
                maxCurrentKnots = 2.5,
                warnWindAgainstTide = true
            ),
            notes = "Premier south Whidbey salmon bar; S/SE winds build steep chop on ebb.",
            sortOrder = 6
        ),
        FishingSpot(
            id = "puget-everett-mukilteo",
            name = "Everett / Mukilteo",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.951,
            longitude = -122.299,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9447659",
            noaaCurrentStationId = "PUG1605",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(270, 340)),
                maxWaveFeet = 3.0,
                maxCurrentKnots = 2.0,
                warnWindAgainstTide = true
            ),
            notes = "Port Gardner & Hat Island drift; often calmer than central Sound.",
            sortOrder = 7
        ),
        FishingSpot(
            id = "puget-point-no-point",
            name = "Point No Point",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.912,
            longitude = -122.525,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9444900",
            noaaCurrentStationId = "PUG1616",
            rules = SpotRules(
                maxWindKnots = 13.0,
                exposedWindArcs = listOf(CompassArc(310, 45), CompassArc(135, 200)),
                maxWaveFeet = 3.5,
                maxCurrentKnots = 3.0,
                warnWindAgainstTide = true
            ),
            notes = "Heavy tide rips off the point; watch NW vs flood and SE vs ebb.",
            sortOrder = 8
        ),
        FishingSpot(
            id = "puget-bush-point",
            name = "Bush Point (Whidbey)",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 48.031,
            longitude = -122.607,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9444900",
            noaaCurrentStationId = "PUG1616",
            rules = SpotRules(
                maxWindKnots = 13.0,
                exposedWindArcs = listOf(CompassArc(280, 350), CompassArc(140, 210)),
                maxWaveFeet = 3.5,
                maxCurrentKnots = 3.2,
                warnWindAgainstTide = true
            ),
            notes = "Admiralty Inlet chokepoint; big current surges on spring tides.",
            sortOrder = 9
        ),
        FishingSpot(
            id = "puget-deception-pass",
            name = "Deception Pass",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 48.406,
            longitude = -122.644,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9448794",
            noaaCurrentStationId = "PUG1701",
            rules = SpotRules(
                maxWindKnots = 13.0,
                exposedWindArcs = listOf(CompassArc(240, 320)),
                maxWaveFeet = 3.5,
                maxCurrentKnots = 4.0,
                warnWindAgainstTide = true
            ),
            notes = "Extreme tidal currents up to 7–8 kt; time transits strictly around slack.",
            sortOrder = 10
        ),
        FishingSpot(
            id = "puget-anacortes-guemes",
            name = "Anacortes / Guemes Channel",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 48.523,
            longitude = -122.616,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9448794",
            noaaCurrentStationId = "PUG1701",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(250, 320)),
                maxWaveFeet = 3.0,
                maxCurrentKnots = 3.0,
                warnWindAgainstTide = true
            ),
            notes = "Gateway to Rosario Strait, Lopez Pass, and Thatcher Pass.",
            sortOrder = 11
        ),
        FishingSpot(
            id = "puget-friday-harbor",
            name = "San Juan Islands / Friday Harbor",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 48.536,
            longitude = -123.011,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9449880",
            noaaCurrentStationId = "PUG1701",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(120, 200)),
                maxWaveFeet = 3.5,
                maxCurrentKnots = 3.5,
                warnWindAgainstTide = true
            ),
            notes = "San Juan Channel & Cattle Point; verify Haro/Rosario crossings.",
            sortOrder = 12
        ),
        FishingSpot(
            id = "puget-agate-pass",
            name = "Bainbridge / Agate Pass",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.711,
            longitude = -122.564,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9447130",
            noaaCurrentStationId = "PUG1501",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(20, 80)),
                maxWaveFeet = 2.5,
                maxCurrentKnots = 3.5,
                warnWindAgainstTide = true
            ),
            notes = "Protected from most S/W winds; strong narrows current beneath bridge.",
            sortOrder = 13
        ),
        FishingSpot(
            id = "puget-bremerton-rich-passage",
            name = "Bremerton / Rich Passage",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.562,
            longitude = -122.589,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9445958",
            noaaCurrentStationId = "PUG1513",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(60, 140)),
                maxWaveFeet = 2.5,
                maxCurrentKnots = 3.0,
                warnWindAgainstTide = true
            ),
            notes = "Sinclair Inlet & Rich Passage; fast currents around Orchard Point.",
            sortOrder = 14
        ),
        FishingSpot(
            id = "puget-point-robinson",
            name = "Vashon / Point Robinson",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.388,
            longitude = -122.374,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9446484",
            noaaCurrentStationId = "PUG1524",
            rules = SpotRules(
                maxWindKnots = 14.0,
                exposedWindArcs = listOf(CompassArc(340, 60), CompassArc(140, 210)),
                maxWaveFeet = 3.0,
                maxCurrentKnots = 2.5,
                warnWindAgainstTide = true
            ),
            notes = "East Passage tide line off Maury Island; good blackmouth & coho lane.",
            sortOrder = 15
        ),
        FishingSpot(
            id = "puget-commencement-bay",
            name = "Tacoma / Commencement Bay",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.285,
            longitude = -122.444,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9446484",
            noaaCurrentStationId = "PUG1524",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(290, 350)),
                maxWaveFeet = 3.0,
                maxCurrentKnots = 2.5,
                warnWindAgainstTide = true
            ),
            notes = "Clay Banks & Browns Point; sheltered from S/SE winds.",
            sortOrder = 16
        ),
        FishingSpot(
            id = "puget-olympia-budd-inlet",
            name = "Olympia / Budd Inlet",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.075,
            longitude = -122.905,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9446969",
            noaaCurrentStationId = "PUG1528",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(330, 30)),
                maxWaveFeet = 2.5,
                maxCurrentKnots = 2.0,
                warnWindAgainstTide = true
            ),
            notes = "South Sound sheltered inlet; watch large negative low tides at launches.",
            sortOrder = 17
        ),
        FishingSpot(
            id = "puget-port-angeles",
            name = "Port Angeles / Ediz Hook",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 48.136,
            longitude = -123.433,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9444090",
            noaaCurrentStationId = "PUG1625",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(240, 320)),
                maxWaveFeet = 4.5,
                maxCurrentKnots = 3.0,
                warnWindAgainstTide = true
            ),
            notes = "Strait of Juan de Fuca; big W swell/ebb stacks quickly outside the Hook.",
            sortOrder = 18
        ),
        FishingSpot(
            id = "puget-neah-bay",
            name = "Neah Bay / Cape Flattery",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_OFFSHORE,
            latitude = 48.371,
            longitude = -124.612,
            timeZoneId = "America/Los_Angeles",
            noaaTideStationId = "9443090",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(220, 340)),
                maxWaveFeet = 6.0,
                warnWindAgainstTide = false
            ),
            notes = "Swiftsure, Waddah Island & offshore ocean swell gateway.",
            sortOrder = 19
        ),

        // --- Washington Freshwater (8 spots) ---
        FishingSpot(
            id = "wa-skykomish-gold-bar",
            name = "Skykomish River — Gold Bar",
            region = "Washington",
            waterType = WaterType.RIVER,
            latitude = 47.837,
            longitude = -121.666,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "12134500",
            rules = SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false,
                minRiverCfs = 900.0,
                maxRiverCfs = 4500.0
            ),
            notes = "USGS 12134500 Gold Bar gauge. Watch for rapid snowmelt/rain rises.",
            sortOrder = 20,
            isFavorite = true
        ),
        FishingSpot(
            id = "wa-skagit-mount-vernon",
            name = "Skagit River — Mount Vernon",
            region = "Washington",
            waterType = WaterType.RIVER,
            latitude = 48.445,
            longitude = -122.334,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "12200500",
            rules = SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false,
                minRiverCfs = 5000.0,
                maxRiverCfs = 24000.0
            ),
            notes = "USGS 12200500 Mount Vernon gauge.",
            sortOrder = 21
        ),
        FishingSpot(
            id = "wa-snohomish-monroe",
            name = "Snohomish River — Monroe",
            region = "Washington",
            waterType = WaterType.RIVER,
            latitude = 47.831,
            longitude = -122.047,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "12150800",
            rules = SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false,
                minRiverCfs = 1500.0,
                maxRiverCfs = 14000.0
            ),
            notes = "USGS 12150800 near Monroe; combined Skykomish & Snoqualmie flows.",
            sortOrder = 22
        ),
        FishingSpot(
            id = "wa-green-auburn",
            name = "Green River — Auburn",
            region = "Washington",
            waterType = WaterType.RIVER,
            latitude = 47.312,
            longitude = -122.203,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "12113000",
            rules = SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false,
                minRiverCfs = 350.0,
                maxRiverCfs = 3200.0
            ),
            notes = "USGS 12113000 Auburn gauge; dam-regulated below Howard Hanson.",
            sortOrder = 23
        ),
        FishingSpot(
            id = "wa-puyallup",
            name = "Puyallup River — Puyallup",
            region = "Washington",
            waterType = WaterType.RIVER,
            latitude = 47.209,
            longitude = -122.327,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "12101500",
            rules = SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false,
                minRiverCfs = 800.0,
                maxRiverCfs = 5500.0
            ),
            notes = "USGS 12101500; glacial silt spikes during warm afternoon melts.",
            sortOrder = 24
        ),
        FishingSpot(
            id = "wa-nisqually-mckenna",
            name = "Nisqually River — McKenna",
            region = "Washington",
            waterType = WaterType.RIVER,
            latitude = 46.934,
            longitude = -122.559,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "12089500",
            rules = SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false,
                minRiverCfs = 500.0,
                maxRiverCfs = 3800.0
            ),
            notes = "USGS 12089500 McKenna gauge.",
            sortOrder = 25
        ),
        FishingSpot(
            id = "wa-hoh-forks",
            name = "Hoh River — Forks",
            region = "Washington",
            waterType = WaterType.RIVER,
            latitude = 47.807,
            longitude = -124.250,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "12041200",
            rules = SpotRules(
                maxWindKnots = 20.0,
                warnWindAgainstTide = false,
                minRiverCfs = 700.0,
                maxRiverCfs = 5500.0
            ),
            notes = "USGS 12041200 at Hwy 101; Olympic Peninsula steelhead benchmark.",
            sortOrder = 26
        ),
        FishingSpot(
            id = "wa-lake-washington",
            name = "Lake Washington",
            region = "Washington",
            waterType = WaterType.LAKE,
            latitude = 47.620,
            longitude = -122.256,
            timeZoneId = "America/Los_Angeles",
            rules = SpotRules(
                maxWindKnots = 13.0,
                exposedWindArcs = listOf(CompassArc(160, 220)),
                warnWindAgainstTide = false
            ),
            notes = "S/SW fetch builds whitecaps quickly across the mid-lake trench.",
            sortOrder = 27
        ),

        // --- Idaho Freshwater (6 spots) ---
        FishingSpot(
            id = "id-boise-river-glenwood",
            name = "Boise River — Glenwood",
            region = "Idaho",
            waterType = WaterType.RIVER,
            latitude = 43.661,
            longitude = -116.278,
            timeZoneId = "America/Boise",
            usgsSiteId = "13206000",
            rules = SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false,
                minRiverCfs = 250.0,
                maxRiverCfs = 2200.0
            ),
            notes = "Tailwater flow controlled at Lucky Peak; ideal wading under 1,600 cfs.",
            sortOrder = 28,
            isFavorite = true
        ),
        FishingSpot(
            id = "id-salmon-white-bird",
            name = "Salmon River — White Bird",
            region = "Idaho",
            waterType = WaterType.RIVER,
            latitude = 45.750,
            longitude = -116.323,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "13317000",
            rules = SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false,
                minRiverCfs = 3000.0,
                maxRiverCfs = 18000.0
            ),
            notes = "USGS 13317000 White Bird gauge; steelhead & smallmouth corridor.",
            sortOrder = 29
        ),
        FishingSpot(
            id = "id-clearwater-orofino",
            name = "Clearwater River — Orofino",
            region = "Idaho",
            waterType = WaterType.RIVER,
            latitude = 46.478,
            longitude = -116.256,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "13340000",
            rules = SpotRules(
                maxWindKnots = 18.0,
                warnWindAgainstTide = false,
                minRiverCfs = 1800.0,
                maxRiverCfs = 16000.0
            ),
            notes = "USGS 13340000 Orofino gauge; winter B-run steelhead water.",
            sortOrder = 30
        ),
        FishingSpot(
            id = "id-henrys-fork-ashton",
            name = "Henry's Fork — Ashton",
            region = "Idaho",
            waterType = WaterType.RIVER,
            latitude = 44.070,
            longitude = -111.500,
            timeZoneId = "America/Boise",
            usgsSiteId = "13046000",
            rules = SpotRules(
                maxWindKnots = 15.0,
                warnWindAgainstTide = false,
                minRiverCfs = 450.0,
                maxRiverCfs = 2500.0
            ),
            notes = "USGS 13046000 near Ashton; dry-fly drift & wade flows.",
            sortOrder = 31
        ),
        FishingSpot(
            id = "id-silver-creek-picabo",
            name = "Silver Creek — Picabo",
            region = "Idaho",
            waterType = WaterType.RIVER,
            latitude = 43.324,
            longitude = -114.109,
            timeZoneId = "America/Boise",
            usgsSiteId = "13150430",
            rules = SpotRules(
                maxWindKnots = 14.0,
                warnWindAgainstTide = false,
                minRiverCfs = 50.0,
                maxRiverCfs = 260.0
            ),
            notes = "USGS 13150430 spring creek; wind strongly affects technical hatches.",
            sortOrder = 32
        ),
        FishingSpot(
            id = "id-lake-pend-oreille",
            name = "Lake Pend Oreille",
            region = "Idaho",
            waterType = WaterType.LAKE,
            latitude = 48.176,
            longitude = -116.453,
            timeZoneId = "America/Los_Angeles",
            rules = SpotRules(
                maxWindKnots = 13.0,
                exposedWindArcs = listOf(CompassArc(180, 250)),
                warnWindAgainstTide = false
            ),
            notes = "Long S/SW fetch builds heavy lake chop quickly.",
            sortOrder = 33
        ),

        // --- Cabo San Lucas & Baja Sur (3 spots) ---
        FishingSpot(
            id = "mx-cabo-san-lucas",
            name = "Cabo San Lucas — Arch & Offshore",
            region = "Cabo San Lucas",
            waterType = WaterType.SALTWATER_OFFSHORE,
            latitude = 22.876,
            longitude = -109.895,
            timeZoneId = "America/Mazatlan",
            harmonicStationKey = "cabo_san_lucas",
            rules = SpotRules(
                maxWindKnots = 16.0,
                exposedWindArcs = listOf(CompassArc(240, 340)),
                maxWaveFeet = 6.0,
                warnWindAgainstTide = false
            ),
            notes = "Offline harmonic tides + Open-Meteo Pacific swell & sea surface temp.",
            sortOrder = 34,
            isFavorite = true
        ),
        FishingSpot(
            id = "mx-san-jose-del-cabo",
            name = "San José del Cabo / Gordo Banks",
            region = "Cabo San Lucas",
            waterType = WaterType.SALTWATER_OFFSHORE,
            latitude = 23.030,
            longitude = -109.566,
            timeZoneId = "America/Mazatlan",
            harmonicStationKey = "san_jose_del_cabo",
            rules = SpotRules(
                maxWindKnots = 16.0,
                exposedWindArcs = listOf(CompassArc(340, 60)),
                maxWaveFeet = 6.0,
                warnWindAgainstTide = false
            ),
            notes = "Outer & Inner Gordo Banks; Sea of Cortez pelagic & wahoo structure.",
            sortOrder = 35
        ),
        FishingSpot(
            id = "mx-la-paz",
            name = "La Paz / Espíritu Santo",
            region = "Cabo San Lucas",
            waterType = WaterType.SALTWATER_OFFSHORE,
            latitude = 24.162,
            longitude = -110.320,
            timeZoneId = "America/Mazatlan",
            harmonicStationKey = "la_paz",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(330, 45)),
                maxWaveFeet = 5.0,
                warnWindAgainstTide = false
            ),
            notes = "Cerralvo Channel & Espíritu Santo; watch winter El Norte NW winds.",
            sortOrder = 36
        ),
        FishingSpot(
            id = "mx-east-cape",
            name = "East Cape / Los Barriles",
            region = "Cabo San Lucas",
            waterType = WaterType.SALTWATER_OFFSHORE,
            latitude = 23.680,
            longitude = -109.690,
            timeZoneId = "America/Mazatlan",
            harmonicStationKey = "east_cape",
            rules = SpotRules(
                maxWindKnots = 16.0,
                exposedWindArcs = listOf(CompassArc(340, 90)),
                maxWaveFeet = 5.5,
                warnWindAgainstTide = false
            ),
            notes = "Sea of Cortez marlin, roosterfish & dorado corridor; offline harmonic tides.",
            sortOrder = 37
        ),
        FishingSpot(
            id = "mx-loreto",
            name = "Loreto / Isla Carmen",
            region = "Cabo San Lucas",
            waterType = WaterType.SALTWATER_OFFSHORE,
            latitude = 26.012,
            longitude = -111.340,
            timeZoneId = "America/Mazatlan",
            harmonicStationKey = "loreto",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(320, 60)),
                maxWaveFeet = 5.0,
                warnWindAgainstTide = false
            ),
            notes = "Isla Carmen & Danzante channel yellowtail/dorado; offline harmonic tides.",
            sortOrder = 38
        ),
        FishingSpot(
            id = "mx-magdalena-bay",
            name = "Magdalena Bay / San Carlos",
            region = "Cabo San Lucas",
            waterType = WaterType.SALTWATER_OFFSHORE,
            latitude = 24.790,
            longitude = -112.110,
            timeZoneId = "America/Mazatlan",
            harmonicStationKey = "magdalena_bay",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(270, 350)),
                maxWaveFeet = 6.0,
                warnWindAgainstTide = false
            ),
            notes = "Pacific estero & offshore Ridge wahoo/tuna gateway; offline harmonic tides.",
            sortOrder = 39
        ),

        // --- BC / Gulf Islands & San Juan Overlap (3 spots via CHS IWLS) ---
        FishingSpot(
            id = "bc-victoria-constance-bank",
            name = "Victoria / Constance Bank",
            region = "BC / Gulf Islands",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 48.412,
            longitude = -123.368,
            timeZoneId = "America/Vancouver",
            noaaTideStationId = "CHS:07120",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(230, 300), CompassArc(80, 140)),
                maxWaveFeet = 4.0,
                maxCurrentKnots = 3.5,
                warnWindAgainstTide = true
            ),
            notes = "CHS Victoria Harbour (07120) tides; halibut & chinook drift off Victoria.",
            sortOrder = 40
        ),
        FishingSpot(
            id = "bc-sidney-haro-strait",
            name = "Sidney / Haro Strait",
            region = "BC / Gulf Islands",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 48.650,
            longitude = -123.395,
            timeZoneId = "America/Vancouver",
            noaaTideStationId = "CHS:07110",
            rules = SpotRules(
                maxWindKnots = 14.0,
                exposedWindArcs = listOf(CompassArc(320, 45), CompassArc(120, 190)),
                maxWaveFeet = 3.5,
                maxCurrentKnots = 3.5,
                warnWindAgainstTide = true
            ),
            notes = "CHS Patricia Bay / Sidney (07110) tides; San Juan & Gulf Islands overlap.",
            sortOrder = 41
        ),
        FishingSpot(
            id = "bc-sooke-otter-point",
            name = "Sooke / Otter Point",
            region = "BC / Gulf Islands",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 48.359,
            longitude = -123.812,
            timeZoneId = "America/Vancouver",
            noaaTideStationId = "CHS:07020",
            rules = SpotRules(
                maxWindKnots = 15.0,
                exposedWindArcs = listOf(CompassArc(230, 300)),
                maxWaveFeet = 4.5,
                maxCurrentKnots = 3.5,
                warnWindAgainstTide = true
            ),
            notes = "CHS Sooke (07020) tides; Strait of Juan de Fuca chinook & coho corridor.",
            sortOrder = 42
        )
    )
}

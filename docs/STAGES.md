# Stage test gallery

Every stage of the stage select, played natively on Linux (Vulkan, NVIDIA RTX 3050 laptop GPU) in **Versus -> CPU vs CPU**:
both fighters are played by the game's own AI (the default picks, Juri vs Hakan), one run per stage, with renderer
screenshots every 5 s of the fight. Same method as the Xbox 360 port's stage sweep. Made with
[tools/stage_sweep.sh](../tools/stage_sweep.sh) and [tools/stage_gallery.py](../tools/stage_gallery.py) (2026-11-15).

Status: **all 28 stages load and play to the end of the capture with no stop, at 60 fps. 26 of 28 look clean**;
two show a rendering fault (below, under investigation). fps = median per-second rate over the last 40 s of the
run (the fight), and the lowest second (round changes); draws = most draws in one frame over the same time.

| Cell | Region | Stage | fps | draws | Status |
|---|---|---|---|---|---|
| 1 | North America | Skyscraper Under Construction | 60 (min 50) | 421 | ✅ clean |
| 2 | South Asia | Exciting Street Scene | 60 (min 43) | 506 | ✅ clean |
| 3 | East Asia | Festival At The Old Temple | 60 (min 41) | 514 | ✅ clean |
| 4 | South America | Cosmic Elevator | 60 (min 51) | 372 | ✅ clean |
| 5 | Africa | Solar Eclipse | 60 (min 51) | 443 | ✅ clean |
| 6 | Unknown | Crumbling Laboratory | 60 (min 51) | 478 | ✅ clean |
| 7 | North America | Drive-in At Night | 60 (min 51) | 540 | ✅ clean |
| 8 | East Asia | Crowded Downtown | 60 (min 49) | 477 | ✅ clean |
| 9 | North America | Half-Pipe | 60 (min 51) | 385 | ✅ clean |
| 10 | Europe | Snowy Rail Yard | 60 (min 51) | 437 | ✅ clean |
| 11 | South America | Inland Jungle | 60 (min 51) | 424 | ✅ clean |
| 12 | Africa | Small Airfield | 60 (min 51) | 491 | ⚠️ a block of white noise in the sky (top right) during the fight |
| 13 | South Asia | Beautiful Bay | 60 (min 52) | 397 | ✅ clean |
| 14 | North America | Mad Gear Hideout | 60 (min 51) | 479 | ✅ clean |
| 15 | East Asia | Old Temple | 60 (min 51) | 359 | ✅ clean |
| 16 | Europe | Cruise Ship Stern | 60 (min 51) | 380 | ⚠️ the whole frame, HUD included, washed in cyan |
| 17 | Europe | Historic Distillery | 60 (min 51) | 467 | ✅ clean |
| 18 | East Asia | Deserted Temple | 60 (min 51) | 310 | ✅ clean |
| 19 | Europe | Blast Furnace | 60 (min 52) | 393 | ✅ clean |
| 20 | Unknown | Secret Laboratory | 60 (min 52) | 542 | ✅ clean |
| 21 | East Asia | Overpass | 60 (min 52) | 587 | ✅ clean |
| 22 | Oceania | Volcanic Rim | 60 (min 52) | 295 | ✅ clean |
| 23 | East Asia | Run-down Back Alley | 60 (min 52) | 377 | ✅ clean |
| 24 | Unknown | Jurassic Era Research Facility | 60 (min 53) | 340 | ✅ clean |
| 25 | South America | Pitch-black Jungle | 60 (min 51) | 426 | ✅ clean |
| 26 | South Asia | Morning Mist Bay | 60 (min 51) | 375 | ✅ clean |
| 27 | — | Training Stage | 60 (min 51) | 295 | ✅ clean |
| 28 | East Asia | Pit Stop 109 | 60 (min 52) | 660 | ✅ clean |

Also seen in every stage and not stage-specific: the intro lines (Scaleform text drawn into a texture) come out as
fragments of other letters, because new glyphs are packed over glyphs still in use in the glyph cache (open).

![all stages](media/stages-sheet.jpg)

<table>
  <tr>
    <td align="center"><img src="media/stages/stage_01.jpg" width="300"><br><img src="media/stages/select_01.jpg" width="300"><br><em>1. Skyscraper Under Construction</em></td>
    <td align="center"><img src="media/stages/stage_02.jpg" width="300"><br><img src="media/stages/select_02.jpg" width="300"><br><em>2. Exciting Street Scene</em></td>
    <td align="center"><img src="media/stages/stage_03.jpg" width="300"><br><img src="media/stages/select_03.jpg" width="300"><br><em>3. Festival At The Old Temple</em></td>
  </tr>
  <tr>
    <td align="center"><img src="media/stages/stage_04.jpg" width="300"><br><img src="media/stages/select_04.jpg" width="300"><br><em>4. Cosmic Elevator</em></td>
    <td align="center"><img src="media/stages/stage_05.jpg" width="300"><br><img src="media/stages/select_05.jpg" width="300"><br><em>5. Solar Eclipse</em></td>
    <td align="center"><img src="media/stages/stage_06.jpg" width="300"><br><img src="media/stages/select_06.jpg" width="300"><br><em>6. Crumbling Laboratory</em></td>
  </tr>
  <tr>
    <td align="center"><img src="media/stages/stage_07.jpg" width="300"><br><img src="media/stages/select_07.jpg" width="300"><br><em>7. Drive-in At Night</em></td>
    <td align="center"><img src="media/stages/stage_08.jpg" width="300"><br><img src="media/stages/select_08.jpg" width="300"><br><em>8. Crowded Downtown</em></td>
    <td align="center"><img src="media/stages/stage_09.jpg" width="300"><br><img src="media/stages/select_09.jpg" width="300"><br><em>9. Half-Pipe</em></td>
  </tr>
  <tr>
    <td align="center"><img src="media/stages/stage_10.jpg" width="300"><br><img src="media/stages/select_10.jpg" width="300"><br><em>10. Snowy Rail Yard</em></td>
    <td align="center"><img src="media/stages/stage_11.jpg" width="300"><br><img src="media/stages/select_11.jpg" width="300"><br><em>11. Inland Jungle</em></td>
    <td align="center"><img src="media/stages/stage_12.jpg" width="300"><br><img src="media/stages/select_12.jpg" width="300"><br><em>12. Small Airfield</em></td>
  </tr>
  <tr>
    <td align="center"><img src="media/stages/stage_13.jpg" width="300"><br><img src="media/stages/select_13.jpg" width="300"><br><em>13. Beautiful Bay</em></td>
    <td align="center"><img src="media/stages/stage_14.jpg" width="300"><br><img src="media/stages/select_14.jpg" width="300"><br><em>14. Mad Gear Hideout</em></td>
    <td align="center"><img src="media/stages/stage_15.jpg" width="300"><br><img src="media/stages/select_15.jpg" width="300"><br><em>15. Old Temple</em></td>
  </tr>
  <tr>
    <td align="center"><img src="media/stages/stage_16.jpg" width="300"><br><img src="media/stages/select_16.jpg" width="300"><br><em>16. Cruise Ship Stern</em></td>
    <td align="center"><img src="media/stages/stage_17.jpg" width="300"><br><img src="media/stages/select_17.jpg" width="300"><br><em>17. Historic Distillery</em></td>
    <td align="center"><img src="media/stages/stage_18.jpg" width="300"><br><img src="media/stages/select_18.jpg" width="300"><br><em>18. Deserted Temple</em></td>
  </tr>
  <tr>
    <td align="center"><img src="media/stages/stage_19.jpg" width="300"><br><img src="media/stages/select_19.jpg" width="300"><br><em>19. Blast Furnace</em></td>
    <td align="center"><img src="media/stages/stage_20.jpg" width="300"><br><img src="media/stages/select_20.jpg" width="300"><br><em>20. Secret Laboratory</em></td>
    <td align="center"><img src="media/stages/stage_21.jpg" width="300"><br><img src="media/stages/select_21.jpg" width="300"><br><em>21. Overpass</em></td>
  </tr>
  <tr>
    <td align="center"><img src="media/stages/stage_22.jpg" width="300"><br><img src="media/stages/select_22.jpg" width="300"><br><em>22. Volcanic Rim</em></td>
    <td align="center"><img src="media/stages/stage_23.jpg" width="300"><br><img src="media/stages/select_23.jpg" width="300"><br><em>23. Run-down Back Alley</em></td>
    <td align="center"><img src="media/stages/stage_24.jpg" width="300"><br><img src="media/stages/select_24.jpg" width="300"><br><em>24. Jurassic Era Research Facility</em></td>
  </tr>
  <tr>
    <td align="center"><img src="media/stages/stage_25.jpg" width="300"><br><img src="media/stages/select_25.jpg" width="300"><br><em>25. Pitch-black Jungle</em></td>
    <td align="center"><img src="media/stages/stage_26.jpg" width="300"><br><img src="media/stages/select_26.jpg" width="300"><br><em>26. Morning Mist Bay</em></td>
    <td align="center"><img src="media/stages/stage_27.jpg" width="300"><br><img src="media/stages/select_27.jpg" width="300"><br><em>27. Training Stage</em></td>
  </tr>
  <tr>
    <td align="center"><img src="media/stages/stage_28.jpg" width="300"><br><img src="media/stages/select_28.jpg" width="300"><br><em>28. Pit Stop 109</em></td>
  </tr>
</table>

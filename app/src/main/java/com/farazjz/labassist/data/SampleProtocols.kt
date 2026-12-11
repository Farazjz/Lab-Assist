package com.farazjz.labassist.data

/**
 * Sample protocol pre-loaded on first launch so the user immediately sees how
 * the app works. It can be edited or deleted like any other protocol.
 */
object SampleProtocols {

    fun build(): Protocol = Protocol(
        name = "THP-1 Subculture (Suspension)",
        steps = listOf(
            LabStep(
                title = "Warm up & sterilize the hood",
                seconds = 900,
                detail = "Warm complete RPMI medium (10 percent FBS, 1 percent penicillin-streptomycin) in the 37 degree water bath. Turn on the biosafety cabinet UV lamp for 15 minutes, then switch it off. Wipe every surface with 70 percent ethanol and let it dry."
            ),
            LabStep(
                title = "Gather sterile consumables",
                seconds = 300,
                detail = "Bring serological pipettes, sterile tubes, fresh T25 or T75 flasks and the media bottle into the hood. Spray everything with 70 percent ethanol before it crosses the air barrier."
            ),
            LabStep(
                title = "Check cells under the microscope",
                seconds = 300,
                detail = "Confirm THP-1 density between 2 and 8 times ten to the five cells per millilitre and viability above 90 percent. Look for clumping, contamination or unusual morphology before you continue."
            ),
            LabStep(
                title = "Mix the culture gently",
                seconds = 120,
                detail = "Pipette the suspension up and down five to eight times with a 10 millilitre pipette to break clumps. THP-1 grows in suspension, so no centrifuge is needed for a routine split."
            ),
            LabStep(
                title = "Seed the new flask",
                seconds = 300,
                detail = "Add fresh warm medium to a new flask, then seed cells to a final density of 2 times ten to the five cells per millilitre. A typical split ratio is 1 to 3 up to 1 to 5."
            ),
            LabStep(
                title = "Label & return to incubator",
                seconds = 180,
                detail = "Label the flask with cell line, passage number and today's date. Lay it flat in the 37 degree incubator with 5 percent CO2. Do not stack more than two flasks high."
            ),
            LabStep(
                title = "Clean up the hood",
                seconds = 600,
                detail = "Remove all consumables, discard tips and pipettes into biohazard waste, wipe all surfaces with 70 percent ethanol, restock pipettes and switch the UV lamp on for 15 minutes."
            ),
            LabStep(
                title = "Record today's notes",
                seconds = 300,
                detail = "Log passage number, density, viability and any observations in your lab notebook or spreadsheet so the next session starts from known conditions."
            )
        )
    )
}

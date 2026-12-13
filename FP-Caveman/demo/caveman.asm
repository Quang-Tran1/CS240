# Caveman Assembly demo

.data
pile:     .word 3, 5, 7, 9            # rocks in the cave
count:    .word 4
hello:    .asciiz "UGH! Caveman count rocks in cave...\n"
total:    .asciiz "Total weight: "
smashed:  .asciiz "\nSMASH 6 and 7: "
smaller:  .asciiz "\nIs 5 SMALLER 9? "
bigger:   .asciiz "\nIs 9 SMALLER 5? "
left:     .asciiz "\n9 TAKE AWAY 5: "
hunted:   .asciiz "\nHUNT double 21: "
bye:      .asciiz "\nCaveman SLEEP now. ZZZ\n"

.text
main:
        YELL hello
        POINT rock1 AT pile                 # rock1 = address of first rock
        POINT rock9 AT count
        GRAB rock2 FROM cave(rock9 + 0)     # rock2 = how many rocks (4)
        rock0 BE NOTHING AND 0              # rock0 = running total

loop:   IF rock2 SAME NOTHING RUN TO done   # no rocks left? done
        GRAB rock3 FROM cave(rock1 + 0)     # rock3 = this rock
        rock0 BE rock0 AND rock3            # total = total + rock
        rock1 BE rock1 AND 4                # next spot in cave
        rock2 BE rock2 AND -1               # one less rock
        RUN TO loop

done:   STASH rock0 IN cave(rock9 + 0)      # keep the total in the cave
        GRAB rock8 FROM cave(rock9 + 0)     # and grab it back out
        YELL total
        YELL rock8                          # 24

        rock4 BE NOTHING AND 6
        rock5 BE NOTHING AND 7
        SMASH rock4 rock5
        EAT rock6                           # rock6 = 42
        YELL smashed
        YELL rock6

        rock5 BE NOTHING AND 5
        rock6 BE NOTHING AND 9
        rock7 BE rock5 SMALLER rock6?       # 1
        YELL smaller
        YELL rock7
        rock7 BE rock6 SMALLER rock5 ?      # 0
        YELL bigger
        YELL rock7

        rock3 BE rock6 TAKE AWAY rock5      # 4
        YELL left
        YELL rock3

        rock0 BE NOTHING AND 21
        HUNT double                         # rock0 = 42
        YELL hunted
        YELL rock0

        POINT rock4 AT sleep                # RUN WHERE with a rock
        IF rock0 NOT SAME rock3 RUN TO skip
        YELL hello                          # never runs: 42 is not 4
skip:   RUN WHERE rock4 SAY

double: rock0 BE rock0 AND rock0
        RUN WHERE HOME SAY                  # back to where HUNT left

sleep:  YELL bye
        SLEEP

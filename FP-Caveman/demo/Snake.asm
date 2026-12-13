# Snake in Caveman Assembly (translated from HW4 "3. Snake.asm")
#
# Bitmap Display Setting
# Unit Width / Height in Pixels	: 2
# Display Width / Height	: 512
# Base address for display	: 0x10010000 (static data)
#
# Type in the Keyboard MMIO Simulator: W = up, A = left, S = down, D = right
#
# Rocks used here (MIPS register -> caveman):
#   $t0-$t6 -> rock0-rock6       everyday rocks
#   $s0-$s7 -> boulder0-boulder7 heavy rocks, kept across a HUNT
#   $a0-$a3 -> pebble0-pebble3   tossed to a HUNT
#   $v0-$v1 -> meat0-meat1       what a HUNT brings back
#   $sp -> PILE, $ra -> HOME, $zero -> NOTHING
#   rock9 stands in for $at where MIPS hid an extra step (sb $t0, grid+114)
#
# Each line's comment is the MIPS line it came from.

.eqv KEY_CONTROL  0xFFFF0000     # bit 0 = a key is ready
.eqv KEY_DATA     0xFFFF0004     # the typed character
.eqv GRASS_LIGHT  0x00AAD751
.eqv GRASS_DARK   0x00A2D149
.eqv MODAL_BORDER 0x004A752C
.eqv MODAL_GREEN  0x00578A34
.eqv TICK_MS      100            # pause between moves

.data
frame_buffer:   .space 262144    # 256 x 256 units, must stay first (0x10010000)

# The board is 16 x 16 cells of 16 x 16 units, cell = row * 16 + column
grid:           .space 256       # 0 = empty, else 1 + direction to the next segment
direction_keys: .asciiz "dsaw"   # index = direction: 0 right, 1 down, 2 left, 3 up
direction_dx:   .byte 1, 0, -1, 0
direction_dy:   .byte 0, 1, 0, -1

# Bitmap strings: one character per unit, '.' = see-through, '/' = next row
palette_keys:   .asciiz "BWKRHSGs#"
palette_colors: .word 0x004F7CF6     # B snake
                .word 0x00FFFFFF     # W eye
                .word 0x001C469E     # K pupil
                .word 0x00E7471D     # R apple
                .word 0x00EE755C     # H apple shine
                .word 0x00976E4C     # S stem
                .word 0x0049C527     # G leaf
                .word 0x0094BD46     # s shadow
                .word 0x00FFFFFF     # # text

# Snake sprites face right and are turned by DrawBitmap
sprite_head:    .ascii  ".......WWW....../"
                .ascii  "BBBBBBWWWWWBB.../"
                .ascii  "BBBBBWWWWKKKBB../"
                .ascii  "BBBBBWWWWKKKBBB./"
                .ascii  "BBBBBWWWWKKKBBB./"
                .ascii  "BBBBBBWWWWWBBBBB/"
                .ascii  "BBBBBBBWWWBBBBKB/"
                .ascii  "BBBBBBBBBBBBBBBB/"
                .ascii  "BBBBBBBBBBBBBBBB/"
                .ascii  "BBBBBBBWWWBBBBKB/"
                .ascii  "BBBBBBWWWWWBBBBB/"
                .ascii  "BBBBBWWWWKKKBBB./"
                .ascii  "BBBBBWWWWKKKBBB./"
                .ascii  "BBBBBWWWWKKKBB../"
                .ascii  "BBBBBBWWWWWBB.../"
                .asciiz ".......WWW......"

sprite_tail:    .ascii  "................/"
                .ascii  ".....BBBBBBBBBBB/"
                .ascii  "...BBBBBBBBBBBBB/"
                .ascii  "..BBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  "..BBBBBBBBBBBBBB/"
                .ascii  "...BBBBBBBBBBBBB/"
                .ascii  ".....BBBBBBBBBBB/"
                .asciiz "................"

# Half a body segment; a body cell is one half toward each neighbor
sprite_body:    .ascii  "................/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .ascii  ".BBBBBBBBBBBBBBB/"
                .asciiz "................"

sprite_apple:   .ascii  ".......S.GGG..../"
                .ascii  ".......SGGG...../"
                .ascii  "......RRRR....../"
                .ascii  "....RRRRRRRR..../"
                .ascii  "...RHHRRRRRRR.../"
                .ascii  "...RHRRRRRRRR.../"
                .ascii  "..RRRRRRRRRRRR../"
                .ascii  "..RRRRRRRRRRRR../"
                .ascii  "..RRRRRRRRRRRR../"
                .ascii  "..RRRRRRRRRRRR../"
                .ascii  "..sRRRRRRRRRRs../"
                .ascii  "..sRRRRRRRRRRs../"
                .ascii  "...sRRRRRRRRs.../"
                .ascii  "...sssRRRRsss.../"
                .ascii  "....ssssssss..../"
                .asciiz "......ssss......"

# Font: the first character of each entry is the key, the rest is its bitmap
font:           .asciiz "Y#...#/#...#/.#.#./..#../..#../..#../..#.."
                .asciiz "o...../...../.###./#...#/#...#/#...#/.###."
                .asciiz "u...../...../#...#/#...#/#...#/#...#/.###."
                .asciiz "l#/#/#/#/#/#/#"
                .asciiz "s...../...../.####/#..../.###./....#/####."
                .asciiz "e...../...../.###./#...#/#####/#..../.###."
                .asciiz "w...../...../#...#/#...#/#.#.#/#.#.#/.#.#."
                .asciiz "i#/./#/#/#/#/#"
                .asciiz "n...../...../####./#...#/#...#/#...#/#...#"
                .asciiz "!#/#/#/#/#/./#"
                .asciiz "0.###./#...#/#...#/#...#/#...#/#...#/.###."
                .asciiz "1..#../.##../..#../..#../..#../..#../.###."
                .asciiz "2.###./#...#/....#/...#./..#../.#.../#####"
                .asciiz "3####./....#/....#/.###./....#/....#/####."
                .asciiz "4#...#/#...#/#...#/#####/....#/....#/....#"
                .asciiz "5#####/#..../####./....#/....#/#...#/.###."
                .asciiz "6.###./#..../#..../####./#...#/#...#/.###."
                .asciiz "7#####/....#/...#./..#../..#../..#../..#.."
                .asciiz "8.###./#...#/#...#/.###./#...#/#...#/.###."
                .asciiz "9.###./#...#/#...#/.####/....#/....#/.###."
                .asciiz "@...SGG./.RRSRR./RHRRRRR/RRRRRRR/RRRRRRR/.RRRRR./..RRR.."
                .asciiz " ..."
                .byte 0                      # end of font

# Rectangles: x, y, width, height, color
cell_rect:      .word 0, 0, 16, 16, 0
modal_border:   .word 88, 108, 80, 40, MODAL_BORDER
modal_fill:     .word 90, 110, 76, 36, MODAL_GREEN

text_win:       .asciiz "You win!"
text_lose:      .asciiz "You lose!"
score_text:     .ascii  "@ "                 # apple icon, then the count
score_digits:   .space 4
msg_start:      .asciiz "Press W, A, S or D in the keyboard simulator to start.\n"


.text
Main:
    HUNT DrawBoard                              # jal DrawBoard

    boulder0 BE 116                             # li $s0, 116        head (row 7, column 4)
    boulder1 BE 114                             # li $s1, 114        tail (row 7, column 2)
    boulder2 BE 0                               # li $s2, 0          direction: 0 right, 1 down, 2 left, 3 up
    boulder3 BE 0                               # li $s3, 0          direction of the last move
    boulder4 BE 3                               # li $s4, 3          length
    boulder5 BE 0                               # li $s5, 0          apples eaten
    boulder6 BE 124                             # li $s6, 124        apple (row 7, column 12)
    rock0 BE 1                                  # li $t0, 1          every segment points right (1 + direction)
    rock9 BE 114                                #   (the $at part of sb $t0, grid+114)
    DROP rock0 IN cave(rock9 + grid)            # sb $t0, grid+114
    rock9 BE 115
    DROP rock0 IN cave(rock9 + grid)            # sb $t0, grid+115
    rock9 BE 116
    DROP rock0 IN cave(rock9 + grid)            # sb $t0, grid+116

    pebble0 BE boulder1                         # move $a0, $s1
    POINT pebble1 AT sprite_tail                # la $a1, sprite_tail
    pebble2 BE 0                                # li $a2, 0
    HUNT DrawSprite                             # jal DrawSprite
    pebble0 BE 115                              # li $a0, 115
    pebble1 BE 0                                # li $a1, 0
    pebble2 BE 2                                # li $a2, 2
    HUNT DrawBody                               # jal DrawBody
    pebble0 BE boulder0                         # move $a0, $s0
    POINT pebble1 AT sprite_head                # la $a1, sprite_head
    pebble2 BE 0                                # li $a2, 0
    HUNT DrawSprite                             # jal DrawSprite
    pebble0 BE boulder6                         # move $a0, $s6
    POINT pebble1 AT sprite_apple               # la $a1, sprite_apple
    pebble2 BE 0                                # li $a2, 0
    HUNT DrawSprite                             # jal DrawSprite

    YELL msg_start                              # li $v0, 4 / la $a0, msg_start / syscall
WaitForStart:                                   # the snake waits for the first direction key
    HUNT ReadKey                                # jal ReadKey
    pebble0 BE meat0                            # move $a0, $v0
    HUNT KeyDirection                           # jal KeyDirection
    IF meat0 SMALLER NOTHING RUN TO WaitForStart  # bltz $v0, WaitForStart
    IF meat0 SAME 2 RUN TO WaitForStart         # beq $v0, 2, WaitForStart    can't start by turning around
    boulder2 BE meat0                           # move $s2, $v0

GameLoop:
    NAP TICK_MS                                 # li $v0, 32 / li $a0, TICK_MS / syscall

    HUNT PollKey                                # jal PollKey        turn, but never straight back
    pebble0 BE meat0                            # move $a0, $v0
    HUNT KeyDirection                           # jal KeyDirection
    IF meat0 SMALLER NOTHING RUN TO Move        # bltz $v0, Move
    rock0 BE boulder3 AND 2                     # addi $t0, $s3, 2
    rock0 BE rock0 KEEP 3                       # andi $t0, $t0, 3
    IF meat0 SAME rock0 RUN TO Move             # beq $v0, $t0, Move
    boulder2 BE meat0                           # move $s2, $v0

Move:
    pebble0 BE boulder0                         # move $a0, $s0
    pebble1 BE boulder2                         # move $a1, $s2
    HUNT StepCell                               # jal StepCell
    IF meat0 SMALLER NOTHING RUN TO GameLost    # bltz $v0, GameLost       hit a wall
    boulder7 BE meat0                           # move $s7, $v0            new head cell
    IF boulder7 SAME boulder6 RUN TO Eat        # beq $s7, $s6, Eat

    pebble0 BE boulder1                         # move $a0, $s1            erase the old tail
    HUNT ClearCell                              # jal ClearCell
    PICK pebble1 FROM cave(boulder1 + grid)     # lb $a1, grid($s1)        the tail follows the next segment
    pebble1 BE pebble1 AND -1                   # addi $a1, $a1, -1
    DROP NOTHING IN cave(boulder1 + grid)       # sb $zero, grid($s1)
    pebble0 BE boulder1                         # move $a0, $s1
    HUNT StepCell                               # jal StepCell
    boulder1 BE meat0                           # move $s1, $v0
    pebble0 BE boulder1                         # move $a0, $s1
    POINT pebble1 AT sprite_tail                # la $a1, sprite_tail
    PICK pebble2 FROM cave(boulder1 + grid)     # lb $a2, grid($s1)
    pebble2 BE pebble2 AND -1                   # addi $a2, $a2, -1
    HUNT DrawCell                               # jal DrawCell
    RUN TO MoveHead                             # j MoveHead

Eat:
    boulder4 BE boulder4 AND 1                  # addi $s4, $s4, 1         grow by keeping the tail
    boulder5 BE boulder5 AND 1                  # addi $s5, $s5, 1

MoveHead:
    PICK rock0 FROM cave(boulder7 + grid)       # lb $t0, grid($s7)
    IF rock0 NOT SAME NOTHING RUN TO GameLost   # bnez $t0, GameLost       ran into itself
    rock0 BE boulder2 AND 1                     # addi $t0, $s2, 1
    DROP rock0 IN cave(boulder0 + grid)         # sb $t0, grid($s0)        the old head points to the new head
    DROP rock0 IN cave(boulder7 + grid)         # sb $t0, grid($s7)

    pebble0 BE boulder0                         # move $a0, $s0            the old head becomes body
    pebble1 BE boulder2                         # move $a1, $s2
    pebble2 BE boulder3 AND 2                   # addi $a2, $s3, 2         back toward where it came from
    pebble2 BE pebble2 KEEP 3                   # andi $a2, $a2, 3
    HUNT DrawBody                               # jal DrawBody
    pebble0 BE boulder7                         # move $a0, $s7
    POINT pebble1 AT sprite_head                # la $a1, sprite_head
    pebble2 BE boulder2                         # move $a2, $s2
    HUNT DrawCell                               # jal DrawCell
    boulder0 BE boulder7                        # move $s0, $s7
    boulder3 BE boulder2                        # move $s3, $s2

    IF boulder0 NOT SAME boulder6 RUN TO GameLoop  # bne $s0, $s6, GameLoop  no apple this move
    IF boulder4 SAME 256 RUN TO GameWon         # beq $s4, 256, GameWon    the snake fills the board
    HUNT RandomEmptyCell                        # jal RandomEmptyCell
    boulder6 BE meat0                           # move $s6, $v0
    pebble0 BE boulder6                         # move $a0, $s6
    POINT pebble1 AT sprite_apple               # la $a1, sprite_apple
    pebble2 BE 0                                # li $a2, 0
    HUNT DrawSprite                             # jal DrawSprite
    RUN TO GameLoop                             # j GameLoop

GameWon:
    POINT pebble0 AT text_win                   # la $a0, text_win
    RUN TO GameOver                             # j GameOver
GameLost:
    POINT pebble0 AT text_lose                  # la $a0, text_lose
GameOver:
    pebble1 BE boulder5                         # move $a1, $s5
    HUNT ShowModal                              # jal ShowModal

Exit:
    SLEEP                                       # li $v0, 10 / syscall


# ReadKey() -> meat0 = character typed in the MMIO keyboard
ReadKey:
    rock0 BE KEY_CONTROL                        # li $t0, KEY_CONTROL
ReadKeyWait:
    GRAB rock1 FROM cave(rock0 + 0)             # lw $t1, 0($t0)
    rock1 BE rock1 KEEP 1                       # andi $t1, $t1, 1
    IF rock1 SAME NOTHING RUN TO ReadKeyWait    # beqz $t1, ReadKeyWait
    meat0 BE KEY_DATA                           # lw $v0, KEY_DATA  (address first,
    GRAB meat0 FROM cave(meat0 + 0)             #                    then the word)
    RUN WHERE HOME SAY                          # jr $ra


# PollKey() -> meat0 = character typed, or 0 if no key is waiting
PollKey:
    meat0 BE 0                                  # li $v0, 0
    rock0 BE KEY_CONTROL                        # lw $t0, KEY_CONTROL  (address first,
    GRAB rock0 FROM cave(rock0 + 0)             #                       then the word)
    rock0 BE rock0 KEEP 1                       # andi $t0, $t0, 1
    IF rock0 SAME NOTHING RUN TO PollKeyDone    # beqz $t0, PollKeyDone
    meat0 BE KEY_DATA                           # lw $v0, KEY_DATA
    GRAB meat0 FROM cave(meat0 + 0)
PollKeyDone:
    RUN WHERE HOME SAY                          # jr $ra


# KeyDirection(pebble0 = character) -> meat0 = direction 0-3, or -1 if not W/A/S/D
KeyDirection:
    pebble0 BE pebble0 GLUE 0x20                # ori $a0, $a0, 0x20       lowercase, so W and w both work
    meat0 BE 0                                  # li $v0, 0
KeyDirectionLoop:
    PICK rock0 FROM cave(meat0 + direction_keys)  # lb $t0, direction_keys($v0)
    IF rock0 SAME pebble0 RUN TO KeyDirectionDone # beq $t0, $a0, KeyDirectionDone
    meat0 BE meat0 AND 1                        # addi $v0, $v0, 1
    IF meat0 SMALLER 4 RUN TO KeyDirectionLoop  # blt $v0, 4, KeyDirectionLoop
    meat0 BE -1                                 # li $v0, -1
KeyDirectionDone:
    RUN WHERE HOME SAY                          # jr $ra


# StepCell(pebble0 = cell, pebble1 = direction) -> meat0 = neighbor cell, or -1 off the board
StepCell:
    rock0 BE pebble0 KEEP 15                    # andi $t0, $a0, 15
    PICK rock1 FROM cave(pebble1 + direction_dx)  # lb $t1, direction_dx($a1)
    rock0 BE rock0 AND rock1                    # add $t0, $t0, $t1        column
    rock2 BE pebble0 SHRINK 4                   # srl $t2, $a0, 4
    PICK rock1 FROM cave(pebble1 + direction_dy)  # lb $t1, direction_dy($a1)
    rock2 BE rock2 AND rock1                    # add $t2, $t2, $t1        row
    meat0 BE -1                                 # li $v0, -1
    IF rock0 SMALLER NOTHING RUN TO StepCellDone  # bgeu $t0, 16, StepCellDone  (unsigned: below 0
    IF rock0 NOT SMALLER 16 RUN TO StepCellDone   #                              or 16 and up)
    IF rock2 SMALLER NOTHING RUN TO StepCellDone  # bgeu $t2, 16, StepCellDone
    IF rock2 NOT SMALLER 16 RUN TO StepCellDone
    meat0 BE rock2 GROW 4                       # sll $v0, $t2, 4
    meat0 BE meat0 AND rock0                    # add $v0, $v0, $t0
StepCellDone:
    RUN WHERE HOME SAY                          # jr $ra


# RandomEmptyCell() -> meat0 = a random cell the snake is not on
RandomEmptyCell:
    GUESS pebble0 UNDER 256                     # li $v0, 42 / li $a0, 0 / li $a1, 256 / syscall
    PICK rock0 FROM cave(pebble0 + grid)        # lb $t0, grid($a0)
    IF rock0 NOT SAME NOTHING RUN TO RandomEmptyCell  # bnez $t0, RandomEmptyCell
    meat0 BE pebble0                            # move $v0, $a0
    RUN WHERE HOME SAY                          # jr $ra


# FillRect(pebble0 = rectangle: x, y, width, height, color)
FillRect:
    GRAB rock0 FROM cave(pebble0 + 0)           # lw $t0, 0($a0)           left
    GRAB rock1 FROM cave(pebble0 + 4)           # lw $t1, 4($a0)           top
    GRAB rock2 FROM cave(pebble0 + 8)           # lw $t2, 8($a0)
    rock2 BE rock2 AND rock0                    # add $t2, $t2, $t0        right
    GRAB rock3 FROM cave(pebble0 + 12)          # lw $t3, 12($a0)
    rock3 BE rock3 AND rock1                    # add $t3, $t3, $t1        bottom
    GRAB rock4 FROM cave(pebble0 + 16)          # lw $t4, 16($a0)          color
FillRectRow:
    rock5 BE rock0                              # move $t5, $t0
FillRectColumn:
    rock6 BE rock1 GROW 8                       # sll $t6, $t1, 8          (y * 256 + x) * 4 bytes
    rock6 BE rock6 AND rock5                    # add $t6, $t6, $t5
    rock6 BE rock6 GROW 2                       # sll $t6, $t6, 2
    STASH rock4 IN cave(rock6 + frame_buffer)   # sw $t4, frame_buffer($t6)
    rock5 BE rock5 AND 1                        # addi $t5, $t5, 1
    IF rock5 SMALLER rock2 RUN TO FillRectColumn  # blt $t5, $t2, FillRectColumn
    rock1 BE rock1 AND 1                        # addi $t1, $t1, 1
    IF rock1 SMALLER rock3 RUN TO FillRectRow   # blt $t1, $t3, FillRectRow
    RUN WHERE HOME SAY                          # jr $ra


# ClearCell(pebble0 = cell) - paint the checkered grass back
ClearCell:
    rock0 BE pebble0 KEEP 15                    # andi $t0, $a0, 15
    rock0 BE rock0 GROW 4                       # sll $t0, $t0, 4          x = column * 16
    rock1 BE pebble0 KEEP 0xF0                  # andi $t1, $a0, 0xF0      y = row * 16
    rock2 BE pebble0 SHRINK 4                   # srl $t2, $a0, 4
    rock2 BE rock2 FLIP pebble0                 # xor $t2, $t2, $a0
    rock2 BE rock2 KEEP 1                       # andi $t2, $t2, 1         (row + column) is odd -> dark
    rock3 BE GRASS_LIGHT                        # li $t3, GRASS_LIGHT
    IF rock2 SAME NOTHING RUN TO ClearCellFill  # beqz $t2, ClearCellFill
    rock3 BE GRASS_DARK                         # li $t3, GRASS_DARK
ClearCellFill:
    POINT pebble0 AT cell_rect                  # la $a0, cell_rect
    STASH rock0 IN cave(pebble0 + 0)            # sw $t0, 0($a0)
    STASH rock1 IN cave(pebble0 + 4)            # sw $t1, 4($a0)
    STASH rock3 IN cave(pebble0 + 16)           # sw $t3, 16($a0)
    RUN TO FillRect                             # j FillRect


# DrawBoard() - the whole checkered field
DrawBoard:
    PILE BE PILE AND -8                         # addi $sp, $sp, -8
    STASH HOME IN cave(PILE + 0)                # sw $ra, 0($sp)
    STASH boulder0 IN cave(PILE + 4)            # sw $s0, 4($sp)
    boulder0 BE 0                               # li $s0, 0
DrawBoardLoop:
    pebble0 BE boulder0                         # move $a0, $s0
    HUNT ClearCell                              # jal ClearCell
    boulder0 BE boulder0 AND 1                  # addi $s0, $s0, 1
    IF boulder0 SMALLER 256 RUN TO DrawBoardLoop  # blt $s0, 256, DrawBoardLoop
    GRAB HOME FROM cave(PILE + 0)               # lw $ra, 0($sp)
    GRAB boulder0 FROM cave(PILE + 4)           # lw $s0, 4($sp)
    PILE BE PILE AND 8                          # addi $sp, $sp, 8
    RUN WHERE HOME SAY                          # jr $ra


# DrawSprite(pebble0 = cell, pebble1 = 16x16 bitmap, pebble2 = direction) - over what is there
DrawSprite:
    pebble3 BE pebble2                          # move $a3, $a2
    pebble2 BE pebble1                          # move $a2, $a1
    pebble1 BE pebble0 KEEP 0xF0                # andi $a1, $a0, 0xF0      y = row * 16
    pebble0 BE pebble0 KEEP 15                  # andi $a0, $a0, 15
    pebble0 BE pebble0 GROW 4                   # sll $a0, $a0, 4          x = column * 16
    RUN TO DrawBitmap                           # j DrawBitmap


# DrawCell(pebble0 = cell, pebble1 = 16x16 bitmap, pebble2 = direction) - on fresh grass
DrawCell:
    PILE BE PILE AND -16                        # addi $sp, $sp, -16
    STASH HOME IN cave(PILE + 0)                # sw $ra, 0($sp)
    STASH pebble0 IN cave(PILE + 4)             # sw $a0, 4($sp)
    STASH pebble1 IN cave(PILE + 8)             # sw $a1, 8($sp)
    STASH pebble2 IN cave(PILE + 12)            # sw $a2, 12($sp)
    HUNT ClearCell                              # jal ClearCell
    GRAB HOME FROM cave(PILE + 0)               # lw $ra, 0($sp)
    GRAB pebble0 FROM cave(PILE + 4)            # lw $a0, 4($sp)
    GRAB pebble1 FROM cave(PILE + 8)            # lw $a1, 8($sp)
    GRAB pebble2 FROM cave(PILE + 12)           # lw $a2, 12($sp)
    PILE BE PILE AND 16                         # addi $sp, $sp, 16
    RUN TO DrawSprite                           # j DrawSprite


# DrawBody(pebble0 = cell, pebble1 = direction to next segment, pebble2 = direction to previous)
DrawBody:
    PILE BE PILE AND -12                        # addi $sp, $sp, -12
    STASH HOME IN cave(PILE + 0)                # sw $ra, 0($sp)
    STASH pebble0 IN cave(PILE + 4)             # sw $a0, 4($sp)
    STASH pebble2 IN cave(PILE + 8)             # sw $a2, 8($sp)
    pebble2 BE pebble1                          # move $a2, $a1
    POINT pebble1 AT sprite_body                # la $a1, sprite_body
    HUNT DrawCell                               # jal DrawCell
    GRAB HOME FROM cave(PILE + 0)               # lw $ra, 0($sp)
    GRAB pebble0 FROM cave(PILE + 4)            # lw $a0, 4($sp)
    GRAB pebble2 FROM cave(PILE + 8)            # lw $a2, 8($sp)
    PILE BE PILE AND 12                         # addi $sp, $sp, 12
    POINT pebble1 AT sprite_body                # la $a1, sprite_body
    RUN TO DrawSprite                           # j DrawSprite


# DrawBitmap(pebble0 = x, pebble1 = y, pebble2 = bitmap, pebble3 = direction)
#   Directions 1-3 turn a 16x16 bitmap clockwise from facing right
DrawBitmap:
    rock0 BE 0                                  # li $t0, 0                column
    rock1 BE 0                                  # li $t1, 0                row
DrawBitmapLoop:
    PICK rock2 FROM cave(pebble2 + 0)           # lb $t2, 0($a2)
    IF rock2 SAME NOTHING RUN TO DrawBitmapDone # beqz $t2, DrawBitmapDone
    pebble2 BE pebble2 AND 1                    # addi $a2, $a2, 1
    IF rock2 NOT SAME '/' RUN TO DrawBitmapColor  # bne $t2, '/', DrawBitmapColor
    rock0 BE 0                                  # li $t0, 0                next row
    rock1 BE rock1 AND 1                        # addi $t1, $t1, 1
    RUN TO DrawBitmapLoop                       # j DrawBitmapLoop
DrawBitmapColor:
    IF rock2 SAME '.' RUN TO DrawBitmapNext     # beq $t2, '.', DrawBitmapNext
    rock3 BE 0                                  # li $t3, 0                find the character in the palette
DrawBitmapFind:
    PICK rock4 FROM cave(rock3 + palette_keys)  # lb $t4, palette_keys($t3)
    IF rock4 SAME rock2 RUN TO DrawBitmapTurn   # beq $t4, $t2, DrawBitmapTurn
    rock3 BE rock3 AND 1                        # addi $t3, $t3, 1
    IF rock4 NOT SAME NOTHING RUN TO DrawBitmapFind  # bnez $t4, DrawBitmapFind
    RUN TO DrawBitmapNext                       # j DrawBitmapNext         unknown character: skip
DrawBitmapTurn:
    rock4 BE rock0                              # move $t4, $t0            right: (column, row)
    rock5 BE rock1                              # move $t5, $t1
    IF pebble3 SAME 0 RUN TO DrawBitmapPlot     # beq $a3, 0, DrawBitmapPlot
    rock6 BE 15                                 # li $t6, 15
    rock4 BE rock6 TAKE AWAY rock1              # sub $t4, $t6, $t1        down:  (15 - row, column)
    rock5 BE rock0                              # move $t5, $t0
    IF pebble3 SAME 1 RUN TO DrawBitmapPlot     # beq $a3, 1, DrawBitmapPlot
    rock4 BE rock6 TAKE AWAY rock0              # sub $t4, $t6, $t0        left:  (15 - column, 15 - row)
    rock5 BE rock6 TAKE AWAY rock1              # sub $t5, $t6, $t1
    IF pebble3 SAME 2 RUN TO DrawBitmapPlot     # beq $a3, 2, DrawBitmapPlot
    rock4 BE rock1                              # move $t4, $t1            up:    (row, 15 - column)
    rock5 BE rock6 TAKE AWAY rock0              # sub $t5, $t6, $t0
DrawBitmapPlot:
    rock4 BE rock4 AND pebble0                  # add $t4, $t4, $a0
    rock5 BE rock5 AND pebble1                  # add $t5, $t5, $a1
    rock5 BE rock5 GROW 8                       # sll $t5, $t5, 8          (y * 256 + x) * 4 bytes
    rock5 BE rock5 AND rock4                    # add $t5, $t5, $t4
    rock5 BE rock5 GROW 2                       # sll $t5, $t5, 2
    rock3 BE rock3 GROW 2                       # sll $t3, $t3, 2
    GRAB rock3 FROM cave(rock3 + palette_colors)  # lw $t3, palette_colors($t3)
    STASH rock3 IN cave(rock5 + frame_buffer)   # sw $t3, frame_buffer($t5)
DrawBitmapNext:
    rock0 BE rock0 AND 1                        # addi $t0, $t0, 1
    RUN TO DrawBitmapLoop                       # j DrawBitmapLoop
DrawBitmapDone:
    RUN WHERE HOME SAY                          # jr $ra


# GetGlyph(pebble0 = character) -> meat0 = its bitmap, meat1 = its width (space if unknown)
GetGlyph:
    POINT meat0 AT font                         # la $v0, font
GetGlyphLoop:
    PICK rock0 FROM cave(meat0 + 0)             # lb $t0, 0($v0)
    IF rock0 SAME NOTHING RUN TO GetGlyphMissing  # beqz $t0, GetGlyphMissing
    meat0 BE meat0 AND 1                        # addi $v0, $v0, 1
    IF rock0 SAME pebble0 RUN TO GetGlyphFound  # beq $t0, $a0, GetGlyphFound
GetGlyphSkip:                                   # skip to the next entry
    PICK rock0 FROM cave(meat0 + 0)             # lb $t0, 0($v0)
    meat0 BE meat0 AND 1                        # addi $v0, $v0, 1
    IF rock0 NOT SAME NOTHING RUN TO GetGlyphSkip  # bnez $t0, GetGlyphSkip
    RUN TO GetGlyphLoop                         # j GetGlyphLoop
GetGlyphMissing:
    pebble0 BE ' '                              # li $a0, ' '
    RUN TO GetGlyph                             # j GetGlyph
GetGlyphFound:
    meat1 BE 0                                  # li $v1, 0                width = length of the first row
GetGlyphWidth:
    rock0 BE meat0 AND meat1                    # add $t0, $v0, $v1
    PICK rock0 FROM cave(rock0 + 0)             # lb $t0, 0($t0)
    IF rock0 SAME NOTHING RUN TO GetGlyphDone   # beqz $t0, GetGlyphDone
    IF rock0 SAME '/' RUN TO GetGlyphDone       # beq $t0, '/', GetGlyphDone
    meat1 BE meat1 AND 1                        # addi $v1, $v1, 1
    RUN TO GetGlyphWidth                        # j GetGlyphWidth
GetGlyphDone:
    RUN WHERE HOME SAY                          # jr $ra


# DrawText(pebble0 = x, pebble1 = y, pebble2 = text)
DrawText:
    PILE BE PILE AND -16                        # addi $sp, $sp, -16
    STASH HOME IN cave(PILE + 0)                # sw $ra, 0($sp)
    STASH boulder0 IN cave(PILE + 4)            # sw $s0, 4($sp)
    STASH boulder1 IN cave(PILE + 8)            # sw $s1, 8($sp)
    STASH boulder2 IN cave(PILE + 12)           # sw $s2, 12($sp)
    boulder0 BE pebble0                         # move $s0, $a0
    boulder1 BE pebble1                         # move $s1, $a1
    boulder2 BE pebble2                         # move $s2, $a2
DrawTextLoop:
    PICK pebble0 FROM cave(boulder2 + 0)        # lb $a0, 0($s2)
    IF pebble0 SAME NOTHING RUN TO DrawTextDone # beqz $a0, DrawTextDone
    HUNT GetGlyph                               # jal GetGlyph
    pebble0 BE boulder0                         # move $a0, $s0
    boulder0 BE boulder0 AND meat1              # add $s0, $s0, $v1
    boulder0 BE boulder0 AND 1                  # addi $s0, $s0, 1         glyph width + 1 space
    pebble1 BE boulder1                         # move $a1, $s1
    pebble2 BE meat0                            # move $a2, $v0
    pebble3 BE 0                                # li $a3, 0
    HUNT DrawBitmap                             # jal DrawBitmap
    boulder2 BE boulder2 AND 1                  # addi $s2, $s2, 1
    RUN TO DrawTextLoop                         # j DrawTextLoop
DrawTextDone:
    GRAB HOME FROM cave(PILE + 0)               # lw $ra, 0($sp)
    GRAB boulder0 FROM cave(PILE + 4)           # lw $s0, 4($sp)
    GRAB boulder1 FROM cave(PILE + 8)           # lw $s1, 8($sp)
    GRAB boulder2 FROM cave(PILE + 12)          # lw $s2, 12($sp)
    PILE BE PILE AND 16                         # addi $sp, $sp, 16
    RUN WHERE HOME SAY                          # jr $ra


# TextWidth(pebble0 = text) -> meat0 = width in units
TextWidth:
    PILE BE PILE AND -12                        # addi $sp, $sp, -12
    STASH HOME IN cave(PILE + 0)                # sw $ra, 0($sp)
    STASH boulder0 IN cave(PILE + 4)            # sw $s0, 4($sp)
    STASH boulder1 IN cave(PILE + 8)            # sw $s1, 8($sp)
    boulder0 BE pebble0                         # move $s0, $a0
    boulder1 BE -1                              # li $s1, -1               no space after the last glyph
TextWidthLoop:
    PICK pebble0 FROM cave(boulder0 + 0)        # lb $a0, 0($s0)
    IF pebble0 SAME NOTHING RUN TO TextWidthDone  # beqz $a0, TextWidthDone
    HUNT GetGlyph                               # jal GetGlyph
    boulder1 BE boulder1 AND meat1              # add $s1, $s1, $v1
    boulder1 BE boulder1 AND 1                  # addi $s1, $s1, 1
    boulder0 BE boulder0 AND 1                  # addi $s0, $s0, 1
    RUN TO TextWidthLoop                        # j TextWidthLoop
TextWidthDone:
    meat0 BE boulder1                           # move $v0, $s1
    GRAB HOME FROM cave(PILE + 0)               # lw $ra, 0($sp)
    GRAB boulder0 FROM cave(PILE + 4)           # lw $s0, 4($sp)
    GRAB boulder1 FROM cave(PILE + 8)           # lw $s1, 8($sp)
    PILE BE PILE AND 12                         # addi $sp, $sp, 12
    RUN WHERE HOME SAY                          # jr $ra


# DrawCenteredText(pebble1 = y, pebble2 = text)
DrawCenteredText:
    PILE BE PILE AND -12                        # addi $sp, $sp, -12
    STASH HOME IN cave(PILE + 0)                # sw $ra, 0($sp)
    STASH pebble1 IN cave(PILE + 4)             # sw $a1, 4($sp)
    STASH pebble2 IN cave(PILE + 8)             # sw $a2, 8($sp)
    pebble0 BE pebble2                          # move $a0, $a2
    HUNT TextWidth                              # jal TextWidth
    pebble0 BE 256                              # li $a0, 256              x = (256 - width) / 2
    pebble0 BE pebble0 TAKE AWAY meat0          # sub $a0, $a0, $v0
    pebble0 BE pebble0 HALVE 1                  # sra $a0, $a0, 1
    GRAB HOME FROM cave(PILE + 0)               # lw $ra, 0($sp)
    GRAB pebble1 FROM cave(PILE + 4)            # lw $a1, 4($sp)
    GRAB pebble2 FROM cave(PILE + 8)            # lw $a2, 8($sp)
    PILE BE PILE AND 12                         # addi $sp, $sp, 12
    RUN TO DrawText                             # j DrawText


# IntToString(pebble0 = number, pebble1 = buffer) - writes the digits and a null
IntToString:
    rock1 BE 10                                 # li $t1, 10
    rock0 BE pebble0                            # move $t0, $a0
    rock2 BE pebble1                            # move $t2, $a1
IntToStringCount:                               # one slot per digit
    rock2 BE rock2 AND 1                        # addi $t2, $t2, 1
    rock0 BE rock0 SHARE rock1                  # div $t0, $t1 / mflo $t0
    IF rock0 NOT SAME NOTHING RUN TO IntToStringCount  # bnez $t0, IntToStringCount
    DROP NOTHING IN cave(rock2 + 0)             # sb $zero, 0($t2)
IntToStringDigit:                               # fill from the right
    rock2 BE rock2 AND -1                       # addi $t2, $t2, -1
    rock3 BE pebble0 LEFTOVER rock1             # div $a0, $t1 / mfhi $t3  (before pebble0 changes)
    pebble0 BE pebble0 SHARE rock1              #                mflo $a0
    rock3 BE rock3 AND '0'                      # addi $t3, $t3, '0'
    DROP rock3 IN cave(rock2 + 0)               # sb $t3, 0($t2)
    IF pebble0 NOT SAME NOTHING RUN TO IntToStringDigit  # bnez $a0, IntToStringDigit
    RUN WHERE HOME SAY                          # jr $ra


# ShowModal(pebble0 = title, pebble1 = apples eaten)
ShowModal:
    PILE BE PILE AND -12                        # addi $sp, $sp, -12
    STASH HOME IN cave(PILE + 0)                # sw $ra, 0($sp)
    STASH boulder0 IN cave(PILE + 4)            # sw $s0, 4($sp)
    STASH boulder1 IN cave(PILE + 8)            # sw $s1, 8($sp)
    boulder0 BE pebble0                         # move $s0, $a0
    boulder1 BE pebble1                         # move $s1, $a1

    POINT pebble0 AT modal_border               # la $a0, modal_border
    HUNT FillRect                               # jal FillRect
    POINT pebble0 AT modal_fill                 # la $a0, modal_fill
    HUNT FillRect                               # jal FillRect
    pebble1 BE 125                              # li $a1, 125
    pebble2 BE boulder0                         # move $a2, $s0
    HUNT DrawCenteredText                       # jal DrawCenteredText
    pebble0 BE boulder1                         # move $a0, $s1
    POINT pebble1 AT score_digits               # la $a1, score_digits
    HUNT IntToString                            # jal IntToString
    pebble1 BE 136                              # li $a1, 136
    POINT pebble2 AT score_text                 # la $a2, score_text
    HUNT DrawCenteredText                       # jal DrawCenteredText

    GRAB HOME FROM cave(PILE + 0)               # lw $ra, 0($sp)
    GRAB boulder0 FROM cave(PILE + 4)           # lw $s0, 4($sp)
    GRAB boulder1 FROM cave(PILE + 8)           # lw $s1, 8($sp)
    PILE BE PILE AND 12                         # addi $sp, $sp, 12
    RUN WHERE HOME SAY                          # jr $ra

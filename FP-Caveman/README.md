# CS240 Final Project: Caveman Assembly Language w/ MARS-LE

## Project Files
1. [Demo Files](https://github.com/Quang-Tran1/CS240/tree/main/FP-Caveman/demo)
2. [CavemanAssembly.java](https://github.com/Quang-Tran1/CS240/blob/1673bb6bda789e9d30343e44ad5b0a1d6df8cabd/FP-Caveman/mars/mips/instructions/customlangs/CavemanAssembly.java#L35)

## How to Run
1. Open `Mars.jar` to launch MARS-LE application
2. Then assemble with Caveman through 'Tools' > 'Language Switcher' > 'Select Language' > 'Caveman Assembly'
3. Run any demo programs through 'File' > 'Open' > 'demo' and try any demo projects that interest you

## 10 Test Cases
Code for each test in the table summary is below.

| # | Test | Type | Result |
|---|------|------|--------|
| 1 | Add and subtract (`AND`, `TAKE AWAY`) | Normal | ✅ Pass |
| 2 | Compare (`SMALLER?`, both spellings, equal values) | Normal | ✅ Pass |
| 3 | Multiply (`SMASH` + `EAT`), positive and negative | Normal | ✅ Pass |
| 4 | Remainder (`LEFTOVER`), positive and negative | Normal | ✅ Pass |
| 5 | Memory round trip (`POINT`, `STASH`, `GRAB`) | Normal | ✅ Pass |
| 6 | Loop and branches (`IF SAME`, `IF NOT SAME`, `RUN TO`) | Normal | ✅ Pass |
| 7 | Function call and return (`HUNT`, `RUN WHERE ... SAY`) | Normal | ✅ Pass |
| 8 | Full program: FizzBuzz 1-100 vs. the MIPS version | Normal | ✅ Pass |
| 9 | Number limits and the `NOTHING` rock | Edge | ✅ Pass |
| 10 | Caveman catches mistakes (7 bad programs) | Edge | ✅ Pass |

### 1. Add and subtract (normal)
```
rock0 BE NOTHING AND 7
rock1 BE NOTHING AND 5
rock2 BE rock0 AND rock1
rock3 BE rock0 TAKE AWAY rock1
rock4 BE rock3 AND -10
```
MIPS equivalent:
```
addi $t0, $zero, 7
addi $t1, $zero, 5
add  $t2, $t0, $t1
sub  $t3, $t0, $t1
addi $t4, $t3, -10
```

| | rock2 | rock3 | rock4 |
|---|---|---|---|
| Expected (MIPS) | 12 | 2 | -8 |
| Actual (Caveman) | 12 | 2 | -8 |

**Result: ✅ Pass**

### 2. Compare with SMALLER (normal)
```
rock0 BE NOTHING AND 7
rock1 BE NOTHING AND 5
rock5 BE rock1 SMALLER rock0?      # 5 < 7
rock6 BE rock0 SMALLER rock1 ?     # 7 < 5, written with a space before ?
rock7 BE rock0 SMALLER rock0?      # edge: equal values, 7 < 7
```
MIPS equivalent:
```
addi $t0, $zero, 7
addi $t1, $zero, 5
slt  $t5, $t1, $t0      # 5 < 7
slt  $t6, $t0, $t1      # 7 < 5
slt  $t7, $t0, $t0      # 7 < 7
```

| | rock5 | rock6 | rock7 |
|---|---|---|---|
| Expected (MIPS) | 1 | 0 | 0 |
| Actual (Caveman) | 1 | 0 | 0 |

**Result: ✅ Pass**

### 3. Multiply with SMASH and EAT (normal)
```
rock0 BE NOTHING AND 6
rock1 BE NOTHING AND 7
SMASH rock0 rock1
EAT rock2                # 6 * 7
rock3 BE NOTHING AND -6
SMASH rock3 rock1
EAT rock4                # edge: negative, -6 * 7
```
MIPS equivalent:
```
addi $t0, $zero, 6
addi $t1, $zero, 7
mult $t0, $t1
mflo $t2                # 6 * 7
addi $t3, $zero, -6
mult $t3, $t1
mflo $t4                # -6 * 7
```

| | rock2 | rock4 |
|---|---|---|
| Expected (MIPS) | 42 | -42 |
| Actual (Caveman) | 42 | -42 |

**Result: ✅ Pass**

### 4. Remainder with LEFTOVER (normal)
```
rock0 BE NOTHING AND 47
rock1 BE rock0 LEFTOVER 15       # 47 % 15
rock2 BE NOTHING AND -7
rock3 BE rock2 LEFTOVER 3        # edge: negative dividend, -7 % 3
rock4 BE NOTHING AND -3
rock5 BE NOTHING AND 7
rock6 BE rock5 LEFTOVER rock4    # edge: negative divisor held in a rock, 7 % -3
```
MIPS equivalent:
```
addi $t0, $zero, 47
rem  $t1, $t0, 15       # 47 % 15
addi $t2, $zero, -7
rem  $t3, $t2, 3        # -7 % 3
addi $t4, $zero, -3
addi $t5, $zero, 7
rem  $t6, $t5, $t4      # 7 % -3
```

| | rock1 | rock3 | rock6 |
|---|---|---|---|
| Expected (MIPS) | 2 | -1 | 1 |
| Actual (Caveman) | 2 | -1 | 1 |

**Result: ✅ Pass**: the sign follows the dividend, the same as MIPS.

### 5. Memory round trip with STASH and GRAB (normal)
```
.data
spots: .word 0, 0
.text
POINT rock1 AT spots
rock0 BE NOTHING AND 99
STASH rock0 IN cave(rock1 + 4)    # store 99 in the second word
GRAB rock2 FROM cave(rock1 + 4)   # load it back
GRAB rock3 FROM cave(rock1 + 0)   # first word is untouched
```
MIPS equivalent:
```
.data
spots: .word 0, 0
.text
la   $t1, spots
addi $t0, $zero, 99
sw   $t0, 4($t1)        # store 99 in the second word
lw   $t2, 4($t1)        # load it back
lw   $t3, 0($t1)        # first word is untouched
```

| | rock1 (address) | rock2 | rock3 |
|---|---|---|---|
| Expected (MIPS) | 0x10010000 | 99 | 0 |
| Actual (Caveman) | 0x10010000 | 99 | 0 |

**Result: ✅ Pass**

### 6. Loop and branches (normal)
Adds 10 + 9 + ... + 1, then checks that `IF NOT SAME` skips a line.
```
        rock0 BE NOTHING AND 10           # counter
        rock1 BE NOTHING AND 0            # sum
loop:   IF rock0 SAME NOTHING RUN TO done
        rock1 BE rock1 AND rock0
        rock0 BE rock0 AND -1
        RUN TO loop
done:   rock2 BE NOTHING AND 1
        IF rock2 NOT SAME NOTHING RUN TO end
        rock2 BE NOTHING AND 99           # should be skipped
end:    SLEEP
```
MIPS equivalent:
```
        addi $t0, $zero, 10     # counter
        addi $t1, $zero, 0      # sum
loop:   beq  $t0, $zero, done
        add  $t1, $t1, $t0
        addi $t0, $t0, -1
        j    loop
done:   addi $t2, $zero, 1
        bne  $t2, $zero, end
        addi $t2, $zero, 99     # should be skipped
end:
```

| | rock0 | rock1 (sum) | rock2 |
|---|---|---|---|
| Expected (MIPS) | 0 | 55 | 1 |
| Actual (Caveman) | 0 | 55 | 1 |

**Result: ✅ Pass**

### 7. Function call and return (normal)
```
        rock0 BE NOTHING AND 21
        HUNT double                 # call
        rock1 BE rock0 AND 0        # runs after the return
        POINT rock3 AT finish
        RUN WHERE rock3 SAY         # jump to the address held in a rock
        rock1 BE NOTHING AND -1     # should be skipped
finish: SLEEP
double: rock0 BE rock0 AND rock0
        RUN WHERE HOME SAY          # return (HOME = $ra)
```
MIPS equivalent:
```
        addi $t0, $zero, 21
        jal  double             # call
        addi $t1, $t0, 0        # runs after the return
        la   $t3, finish
        jr   $t3                # jump to the address held in a register
        addi $t1, $zero, -1     # should be skipped
finish: li   $v0, 10            # exit
        syscall
double: add  $t0, $t0, $t0
        jr   $ra                # return
```

| | rock0 | rock1 |
|---|---|---|
| Expected (MIPS) | 42 | 42 |
| Actual (Caveman) | 42 | 42 |

**Result: ✅ Pass**

### 8. Full program: FizzBuzz (normal)
`demo/FizzBuzz.asm` is a line-for-line Caveman translation of a MIPS FizzBuzz (1 to 100). It uses `LEFTOVER`, `IF SAME`, `IF NOT SAME`, `RUN TO`, `YELL` and `SLEEP`.

| | Output |
|---|---|
| Expected (MIPS version) | `1`, `2`, `Fizz`, `4`, `Buzz`, ... `98`, `Fizz`, `Buzz` (100 lines) |
| Actual (Caveman) | Identical, all 100 lines |

**Result: ✅ Pass**

### 9. Number limits and the NOTHING rock (edge)
```
rock0 BE NOTHING AND 32767     # largest number allowed
rock1 BE NOTHING AND -32768    # smallest number allowed
SMASH rock0 rock0
EAT NOTHING                    # try to write into NOTHING
rock2 BE NOTHING AND 0         # NOTHING must still be 0
```
MIPS equivalent:
```
addi $t0, $zero, 32767  # largest number allowed
addi $t1, $zero, -32768 # smallest number allowed
mult $t0, $t0
mflo $zero              # try to write into $zero
addi $t2, $zero, 0      # $zero must still be 0
```
| | rock0 | rock1 | rock2 |
|---|---|---|---|
| Expected (MIPS) | 32767 | -32768 | 0 |
| Actual (Caveman) | 32767 | -32768 | 0 |

One past the limit, `rock0 BE NOTHING AND 32768`, is rejected during assembly with `"32768": operand is out of range`. The real MIPS `addi` instruction also only holds a 16-bit number. MARS accepts `addi $t0, $zero, 32768` in MIPS mode only by expanding it into a pseudo-instruction. With pseudo-instructions turned off, MARS rejects it too.

**Result: ✅ Pass**

### 10. Caveman catches mistakes (edge)
Each line below is its own small program. MARS must stop with the shown error and must not compute a wrong answer.

| | Bad code | Expected error | Actual error |
|---|---|---|---|
| a | `rock2 BE rock1 AND rock1` then `rock3 BE rock2 AND rock1` (rock1 = 32767², so rock2 + rock1 goes past 2³¹ − 1) | arithmetic overflow, as MIPS `add` gives | `UGH! Too many rocks (arithmetic overflow)` |
| b | `rock1 BE rock0 LEFTOVER NOTHING` | divide by zero | `UGH! Caveman cannot share rocks between NOTHING (divide by zero).` |
| c | `GRAB rock0 FROM cave(rock1 + 1)` | address not on a word boundary | `fetch address not aligned on word boundary 0x10010001` |
| d | `rock0 be NOTHING AND 5` (lowercase) | keywords must be CAPS | `UGH! Caveman want "BE" but see "be".` |
| e | `IF rock0 AND rock1 RUN TO x` | wrong caveman word | `UGH! Caveman want "SAME" but see "AND".` |
| f | `IF rock0 SOME rock1 RUN TO x` | unknown word, caught at assembly | `"SOME": operand is of incorrect type` |
| g | `GRAB rock0 FROM cave(rock1+0)` (no spaces around +) | bad format, caught at assembly | `Too few or incorrectly formatted operands. Expected: GRAB rock0 FROM cave(rock1 + -100)` |

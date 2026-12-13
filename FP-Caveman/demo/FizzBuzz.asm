# FizzBuzz in Caveman Assembly

.data
FizzBuzz: .asciiz "FizzBuzz"
Fizz:     .asciiz "Fizz"
Buzz:     .asciiz "Buzz"
NewLine:  .asciiz "\n"                      # MIPS used syscall 11 with '\n'

.text
rock0 BE NOTHING AND 1                      # li $t0, 1
rock1 BE NOTHING AND 101                    # li $t1, 101


loop:
RUN TO PrintItem                            # j PrintItem
PrintItemEnd:

RUN TO PrintNewLine                         # j PrintNewLine
PrintNewLineEnd:

rock0 BE rock0 AND 1                        # addi $t0, $t0, 1
IF rock0 NOT SAME rock1 RUN TO loop         # bne $t0, $t1, loop
RUN TO Exit                                 # j Exit



PrintItem:
rock2 BE rock0 LEFTOVER 15                  # rem $t2, $t0, 15
IF rock2 SAME NOTHING RUN TO PrintFizzBuzz  # beq $t2, $zero, PrintFizzBuzz

rock2 BE rock0 LEFTOVER 3                   # rem $t2, $t0, 3
IF rock2 SAME NOTHING RUN TO PrintFizz      # beq $t2, $zero, PrintFizz

rock2 BE rock0 LEFTOVER 5                   # rem $t2, $t0, 5
IF rock2 SAME NOTHING RUN TO PrintBuzz      # beq $t2, $zero, PrintBuzz

RUN TO PrintNumber                          # j PrintNumber

RUN TO PrintItemEnd                         # j PrintItemEnd



PrintFizzBuzz:
YELL FizzBuzz                               # li $v0, 4 / la $a0, FizzBuzz / syscall
RUN TO PrintItemEnd                         # j PrintItemEnd

PrintFizz:
YELL Fizz                                   # li $v0, 4 / la $a0, Fizz / syscall
RUN TO PrintItemEnd                         # j PrintItemEnd

PrintBuzz:
YELL Buzz                                   # li $v0, 4 / la $a0, Buzz / syscall
RUN TO PrintItemEnd                         # j PrintItemEnd

PrintNumber:
YELL rock0                                  # li $v0, 1 / move $a0, $t0 / syscall
RUN TO PrintItemEnd                         # j PrintItemEnd

PrintNewLine:
YELL NewLine                                # li $v0, 11 / li $a0, '\n' / syscall
RUN TO PrintNewLineEnd                      # j PrintNewLineEnd

Exit:
SLEEP                                       # (MIPS version just ran off the end)

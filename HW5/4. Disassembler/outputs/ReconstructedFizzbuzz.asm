.data
Label1: .asciiz "FizzBuzz"
Label2: .asciiz "Fizz"
Label3: .asciiz "Buzz"

.text
addiu $t0, $zero, 1
addiu $t1, $zero, 101

Label4:
j Label7

Label5:
j Label12

Label6:
addi $t0, $t0, 1
bne $t0, $t1, Label4
j Label13

Label7:
addi $at, $zero, 15
div $t0, $at
mfhi $t2
beq $t2, $zero, Label8
addi $at, $zero, 3
div $t0, $at
mfhi $t2
beq $t2, $zero, Label9
addi $at, $zero, 5
div $t0, $at
mfhi $t2
beq $t2, $zero, Label10
j Label11
j Label5

Label8:
addiu $v0, $zero, 4
lui $at, 4097
ori $a0, $at, 0
syscall
j Label5

Label9:
addiu $v0, $zero, 4
lui $at, 4097
ori $a0, $at, 9
syscall
j Label5

Label10:
addiu $v0, $zero, 4
lui $at, 4097
ori $a0, $at, 14
syscall
j Label5

Label11:
addiu $v0, $zero, 1
addu $a0, $zero, $t0
syscall
j Label5

Label12:
addiu $v0, $zero, 11
addiu $a0, $zero, 10
syscall
j Label6

Label13:

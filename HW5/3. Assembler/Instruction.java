public class Instruction {
    int address;
    String mnemonic;
    String[] operands;

    public Instruction(int address, String mnemonic, String[] operands) {
        this.address = address;
        this.mnemonic = mnemonic;
        this.operands = operands;
    }

}

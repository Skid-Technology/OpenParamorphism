package site.hackery.paramorphism.strategy.controlflow.graph

import org.objectweb.asm.tree.analysis.Analyzer
import org.objectweb.asm.tree.analysis.Interpreter
import org.objectweb.asm.tree.analysis.Value

class ControlFlowAnalyzer<V : Value>(interpreter: Interpreter<V>) : Analyzer<V>(interpreter) {
    val successors: MutableMap<Int, MutableSet<Int>> = LinkedHashMap()

    override fun newControlFlowEdge(insnIndex: Int, successorIndex: Int) {
        successors.getOrPut(insnIndex) { LinkedHashSet() }.add(successorIndex)
        super.newControlFlowEdge(insnIndex, successorIndex)
    }

    override fun newControlFlowExceptionEdge(insnIndex: Int, successorIndex: Int): Boolean {
        successors.getOrPut(insnIndex) { LinkedHashSet() }.add(successorIndex)
        return super.newControlFlowExceptionEdge(insnIndex, successorIndex)
    }
}

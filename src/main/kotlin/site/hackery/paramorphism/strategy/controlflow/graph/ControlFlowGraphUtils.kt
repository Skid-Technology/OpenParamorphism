@file:JvmName("ControlFlowGraphUtils")

package site.hackery.paramorphism.strategy.controlflow.graph

import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.analysis.BasicInterpreter

private fun reverseEdges(edges: Map<Int, Set<Int>>): Map<Int, Set<Int>> {
    val reversed = LinkedHashMap<Int, MutableSet<Int>>()
    for ((source, targets) in edges) {
        for (target in targets) {
            reversed.getOrPut(target) { LinkedHashSet() }.add(source)
        }
    }
    return reversed
}

fun buildBlocks(classNode: ClassNode, methodNode: MethodNode): Set<BasicBlock> {
    if (methodNode.instructions.size() == 0) {
        return emptySet()
    }

    val analyzer = ControlFlowAnalyzer(BasicInterpreter())
    analyzer.analyze(classNode.name, methodNode)
    val successors = analyzer.successors
    val predecessors = reverseEdges(successors)

    val builders = ArrayList<BasicBlockBuilder>()
    var previousEnd = -1

    for ((index, insn) in methodNode.instructions.iterator().withIndex()) {
        if (insn.next == null) {
            builders.add(
                BasicBlockBuilder().apply {
                    firstIndex = previousEnd + 1
                    lastIndex = index
                }
            )
            previousEnd = index
        } else {
            val insnSuccessors = successors[index] ?: continue
            if (insnSuccessors.size == 1) {
                val targetIndex = insnSuccessors.first()
                val targetPredCount = predecessors[targetIndex]?.size ?: 1
                if (targetPredCount == 1) {
                    continue
                }
            }
            builders.add(
                BasicBlockBuilder().apply {
                    firstIndex = previousEnd + 1
                    lastIndex = index
                    successorInstructions.addAll(insnSuccessors.map { methodNode.instructions[it] })
                }
            )
            previousEnd = index
        }
    }

    val resolvedBlocks = LinkedHashMap<BasicBlockBuilder, BasicBlock>()

    fun resolveBlock(builder: BasicBlockBuilder): BasicBlock {
        resolvedBlocks[builder]?.let { return it }

        val block = BasicBlock(
            methodNode.instructions[builder.firstIndex!!],
            methodNode.instructions[builder.lastIndex!!]
        )
        resolvedBlocks[builder] = block

        val successorBuilders = builder.successorInstructions.map { targetInsn ->
            val targetIndex = methodNode.instructions.indexOf(targetInsn)
            builders.first { it.firstIndex == targetIndex }
        }
        block.successors.addAll(successorBuilders.map { resolveBlock(it) })
        return block
    }

    for (builder in builders) {
        resolveBlock(builder)
    }

    return resolvedBlocks.values.toSet()
}
